package app.utuvo.duoplayer.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import app.utuvo.duoplayer.core.DiscoveredHost
import app.utuvo.duoplayer.core.ServerProtocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Discovers local SMB, SFTP, WebDAV, and FTP servers using Android NsdManager (mDNS/Bonjour).
 * Holds a WifiManager.MulticastLock only while actively scanning.
 */
class LanDiscoveryService(context: Context) {
    private val appContext = context.applicationContext
    private val nsdManager = appContext.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val wifiManager = appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private var multicastLock: WifiManager.MulticastLock? = null

    private val _hosts = MutableStateFlow<List<DiscoveredHost>>(emptyList())
    val hosts: StateFlow<List<DiscoveredHost>> = _hosts.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val listeners = mutableListOf<NsdManager.DiscoveryListener>()
    private val foundMap = LinkedHashMap<String, DiscoveredHost>()
    private val resolveQueue = ConcurrentLinkedQueue<Pair<NsdServiceInfo, ServerProtocol>>()
    private val resolving = AtomicBoolean(false)

    private val serviceTypes = listOf(
        "_smb._tcp." to ServerProtocol.SMB,
        "_sftp-ssh._tcp." to ServerProtocol.SFTP,
        "_webdav._tcp." to ServerProtocol.WEBDAV,
        "_ftp._tcp." to ServerProtocol.FTP,
    )

    @Synchronized
    fun startScan() {
        stopScan()
        foundMap.clear()
        _hosts.value = emptyList()
        _isScanning.value = true

        runCatching {
            val lock = wifiManager?.createMulticastLock("DuoPlayerNsdLock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
            multicastLock = lock
        }

        for ((type, proto) in serviceTypes) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    resolveQueue.add(service to proto)
                    drainResolveQueue()
                }
                override fun onServiceLost(service: NsdServiceInfo) {
                    synchronized(this@LanDiscoveryService) {
                        foundMap.remove("${proto.name}:${service.serviceName}")
                        _hosts.value = foundMap.values.sortedBy { it.name.lowercase() }
                    }
                }
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            }
            val registered = runCatching {
                nsdManager.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, listener)
                true
            }.getOrDefault(false)
            if (registered) listeners.add(listener)
        }
    }

    private fun drainResolveQueue() {
        if (!resolving.compareAndSet(false, true)) return
        val next = resolveQueue.poll()
        if (next == null) {
            resolving.set(false)
            return
        }
        val (service, proto) = next
        runCatching {
            @Suppress("DEPRECATION")
            nsdManager.resolveService(
                service,
                object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                        resolving.set(false)
                        drainResolveQueue()
                    }

                    override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val hostAddr = serviceInfo.host
                        val ipv4 = if (hostAddr is Inet4Address) {
                            hostAddr.hostAddress
                        } else {
                            hostAddr?.hostAddress
                        }
                        if (!ipv4.isNullOrBlank()) {
                            val id = "${proto.name}:${serviceInfo.serviceName}"
                            val port = if (serviceInfo.port in 1..65535) serviceInfo.port else proto.defaultPort
                            val host = DiscoveredHost(
                                id = id,
                                name = serviceInfo.serviceName,
                                host = ipv4,
                                port = port,
                                protocol = proto,
                            )
                            synchronized(this@LanDiscoveryService) {
                                foundMap[id] = host
                                _hosts.value = foundMap.values.sortedBy { it.name.lowercase() }
                            }
                        }
                        resolving.set(false)
                        drainResolveQueue()
                    }
                },
            )
        }.onFailure {
            resolving.set(false)
            drainResolveQueue()
        }
    }

    @Synchronized
    fun stopScan() {
        _isScanning.value = false
        resolveQueue.clear()
        for (listener in listeners) {
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        listeners.clear()
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }
}
