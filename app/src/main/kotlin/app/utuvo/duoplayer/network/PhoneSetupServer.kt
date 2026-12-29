package app.utuvo.duoplayer.network

import android.graphics.Bitmap
import android.graphics.Color
import app.utuvo.duoplayer.core.HostUtils
import app.utuvo.duoplayer.core.ServerProfile
import app.utuvo.duoplayer.core.ServerProtocol
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lightweight local HTTP server for Phone-to-TV setup via QR code + 4-digit PIN.
 * Lets TV users add SMB/SFTP/WebDAV/FTP servers, push a stream URL, or add IPTV M3U playlists
 * from their phone browser without typing with the TV remote.
 */
class PhoneSetupServer(
    private val onServerAdded: (ServerProfile, String) -> Unit,
    private val onPlayUrl: (String, String) -> Unit,
    private val onIptvAdded: (String, String) -> Unit,
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var acceptThread: Thread? = null

    var port: Int = 0
        private set
    var pin: String = ""
        private set
    var primaryUrl: String = ""
        private set
    var allUrls: List<String> = emptyList()
        private set
    var qrBitmap: Bitmap? = null
        private set

    fun start(): Boolean {
        stop()
        val socket = openAvailableSocket() ?: return false
        serverSocket = socket
        port = socket.localPort
        pin = String.format("%04d", SecureRandom().nextInt(10_000))

        val ips = detectLocalIpv4Addresses()
        val displayIps = if (ips.isNotEmpty()) ips else listOf("127.0.0.1")
        allUrls = displayIps.map { "http://$it:$port/?pin=$pin" }
        primaryUrl = allUrls.first()
        qrBitmap = generateQrBitmap(primaryUrl, 480)

        running.set(true)
        acceptThread = Thread {
            while (running.get()) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                Thread { handleClient(client) }.apply { isDaemon = true; start() }
            }
        }.apply {
            isDaemon = true
            name = "DuoPlayerPhoneSetup"
            start()
        }
        return true
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptThread = null
    }

    private fun openAvailableSocket(): ServerSocket? {
        for (candidate in 8765..8780) {
            runCatching {
                return ServerSocket(candidate).apply { reuseAddress = true }
            }
        }
        return runCatching { ServerSocket(0) }.getOrNull()
    }

    private fun detectLocalIpv4Addresses(): List<String> {
        val lan = mutableListOf<String>()
        val tailscale = mutableListOf<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        when {
                            ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.") -> lan.add(ip)
                            ip.startsWith("100.") -> tailscale.add(ip)
                        }
                    }
                }
            }
        }
        return (lan + tailscale).distinct()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 10_000
                val input = BufferedInputStream(s.getInputStream())
                val headerBytes = readUntilHeaderEnd(input) ?: return
                val headerText = String(headerBytes, StandardCharsets.ISO_8859_1)
                val lines = headerText.split("\r\n")
                if (lines.isEmpty()) return
                val reqParts = lines[0].split(" ")
                if (reqParts.size < 2) return
                val method = reqParts[0].uppercase()
                val rawTarget = reqParts[1]
                val path = rawTarget.substringBefore('?')
                val query = rawTarget.substringAfter('?', "")
                val queryParams = parseFormEncoded(query)

                var contentLength = 0
                for (i in 1 until lines.size) {
                    val colon = lines[i].indexOf(':')
                    if (colon > 0 && lines[i].substring(0, colon).trim().equals("Content-Length", true)) {
                        contentLength = lines[i].substring(colon + 1).trim().toIntOrNull() ?: 0
                    }
                }

                val bodyText = if (contentLength in 1..65_536) {
                    val buf = ByteArray(contentLength)
                    var readTotal = 0
                    while (readTotal < contentLength) {
                        val n = input.read(buf, readTotal, contentLength - readTotal)
                        if (n <= 0) break
                        readTotal += n
                    }
                    String(buf, 0, readTotal, StandardCharsets.UTF_8)
                } else ""

                val output = s.getOutputStream()

                if (method == "GET" && (path == "/" || path == "/index.html")) {
                    val provided = queryParams["pin"]
                    val html = renderHtml(provided.orEmpty())
                    writeResponse(output, 200, "text/html; charset=utf-8", html)
                    return
                }

                if (method == "POST") {
                    val form = parseFormEncoded(bodyText)
                    val providedPin = form["pin"] ?: queryParams["pin"]
                    if (!HostUtils.looksLikePinValid(pin, providedPin)) {
                        writeResponse(output, 403, "application/json; charset=utf-8", """{"ok":false,"error":"驗證碼錯誤"}""")
                        return
                    }

                    when (path) {
                        "/api/server" -> {
                            val proto = runCatching {
                                ServerProtocol.valueOf(form["protocol"].orEmpty().uppercase())
                            }.getOrDefault(ServerProtocol.SMB)
                            val host = HostUtils.normalizeHost(form["host"].orEmpty())
                            if (host.isBlank()) {
                                writeResponse(output, 400, "application/json; charset=utf-8", """{"ok":false,"error":"請填入主機位址或 IP"}""")
                                return
                            }
                            val portVal = form["port"]?.toIntOrNull()?.takeIf { it in 1..65535 } ?: proto.defaultPort
                            val name = form["name"].orEmpty().trim().ifEmpty { host }
                            val pathVal = HostUtils.normalizeRelativePath(form["path"].orEmpty())
                            val user = form["username"].orEmpty().trim()
                            val pass = form["password"].orEmpty()
                            val profile = ServerProfile(
                                id = UUID.randomUUID().toString(),
                                name = name,
                                protocol = proto,
                                host = host,
                                port = portVal,
                                path = pathVal,
                                username = user,
                                lastUsedEpochMs = System.currentTimeMillis(),
                            )
                            onServerAdded(profile, pass)
                            writeResponse(output, 200, "application/json; charset=utf-8", """{"ok":true,"message":"已加入伺服器，請看電視畫面"}""")
                        }
                        "/api/play" -> {
                            val url = form["url"].orEmpty().trim()
                            if (url.isBlank()) {
                                writeResponse(output, 400, "application/json; charset=utf-8", """{"ok":false,"error":"請填入影片網址"}""")
                                return
                            }
                            val title = form["title"].orEmpty().trim().ifEmpty { HostUtils.extractTitleFromUri(url) }
                            onPlayUrl(url, title)
                            writeResponse(output, 200, "application/json; charset=utf-8", """{"ok":true,"message":"已推送至電視播放"}""")
                        }
                        "/api/iptv" -> {
                            val url = form["url"].orEmpty().trim()
                            if (url.isBlank()) {
                                writeResponse(output, 400, "application/json; charset=utf-8", """{"ok":false,"error":"請填入 M3U 網址"}""")
                                return
                            }
                            val name = form["name"].orEmpty().trim().ifEmpty { "IPTV 清單" }
                            onIptvAdded(name, url)
                            writeResponse(output, 200, "application/json; charset=utf-8", """{"ok":true,"message":"已新增 IPTV 訂閱"}""")
                        }
                        else -> writeResponse(output, 404, "application/json; charset=utf-8", """{"ok":false,"error":"找不到路徑"}""")
                    }
                    return
                }

                writeResponse(output, 404, "text/plain; charset=utf-8", "Not Found")
            }
        }
    }

    private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        var matched = 0
        while (out.size() < 16_384) {
            val b = input.read()
            if (b == -1) return null
            out.write(b)
            matched = when {
                matched == 0 && b == '\r'.code -> 1
                matched == 1 && b == '\n'.code -> 2
                matched == 2 && b == '\r'.code -> 3
                matched == 3 && b == '\n'.code -> 4
                b == '\r'.code -> 1
                else -> 0
            }
            if (matched == 4) return out.toByteArray()
        }
        return out.toByteArray()
    }

    private fun parseFormEncoded(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in raw.split('&')) {
            if (pair.isBlank()) continue
            val k = pair.substringBefore('=')
            val v = pair.substringAfter('=', "")
            val dk = runCatching { URLDecoder.decode(k, StandardCharsets.UTF_8.name()) }.getOrDefault(k)
            val dv = runCatching { URLDecoder.decode(v, StandardCharsets.UTF_8.name()) }.getOrDefault(v)
            result[dk] = dv
        }
        return result
    }

    private fun writeResponse(output: java.io.OutputStream, status: Int, contentType: String, body: String) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val statusText = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            else -> "Not Found"
        }
        val header = buildString {
            append("HTTP/1.1 $status $statusText\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(StandardCharsets.ISO_8859_1)
        output.write(header)
        output.write(bodyBytes)
        output.flush()
    }

    private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
        return runCatching {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8",
            )
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (y in 0 until sizePx) {
                for (x in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    private fun renderHtml(prefillPin: String): String {
        val safePin = prefillPin.replace("\"", "")
        return """
<!DOCTYPE html>
<html lang="zh-Hant">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>DuoPlayer TV 手機快設</title>
<style>
  :root { color-scheme: dark; }
  * { box-sizing: border-box; font-family: -apple-system, BlinkMacSystemFont, "Noto Sans TC", sans-serif; }
  body { margin: 0; padding: 20px; background: linear-gradient(180deg, #050b1a 0%, #0b1c40 100%); color: #f8fafc; min-height: 100vh; }
  .wrap { max-width: 480px; margin: 0 auto; }
  h1 { font-size: 22px; margin: 0 0 6px; }
  .sub { color: #94a3b8; font-size: 13px; margin: 0 0 18px; }
  .card { background: rgba(15, 29, 59, 0.92); border: 1px solid rgba(147, 197, 253, 0.25); border-radius: 16px; padding: 16px; margin-bottom: 14px; }
  .card h2 { font-size: 16px; margin: 0 0 12px; color: #bfdbfe; }
  label { display: block; font-size: 12px; color: #cbd5e1; margin: 10px 0 4px; }
  input, select { width: 100%; padding: 11px 12px; border-radius: 10px; border: 1px solid rgba(148, 163, 184, 0.3); background: #071226; color: #fff; font-size: 15px; }
  button { width: 100%; margin-top: 14px; padding: 12px; border: 0; border-radius: 12px; background: #2563eb; color: #fff; font-size: 15px; font-weight: 700; cursor: pointer; }
  .row { display: grid; grid-template-columns: 1fr 110px; gap: 10px; }
  .msg { margin-top: 10px; font-size: 13px; min-height: 18px; color: #93c5fd; }
  .pin-box { background: rgba(37, 99, 235, 0.18); border: 1px solid rgba(96, 165, 250, 0.45); }
</style>
</head>
<body>
<div class="wrap">
  <h1>DuoPlayer Google TV 手機快設</h1>
  <p class="sub">免用電視遙控器打字，送出後直接同步並加密存在電視鑰匙圈</p>

  <div class="card pin-box">
    <label for="pin">電視上的 4 位數驗證碼</label>
    <input id="pin" maxlength="6" inputmode="numeric" value="$safePin" placeholder="輸入電視畫面上的 4 位數">
  </div>

  <div class="card">
    <h2>1. 新增伺服器（SMB / SFTP / WebDAV / FTP）</h2>
    <label>名稱（好辨識即可）</label>
    <input id="srv-name" placeholder="例如：家裡 NAS 或 Mac Studio">
    <div class="row">
      <div>
        <label>協定</label>
        <select id="srv-proto" onchange="document.getElementById('srv-port').value={SMB:445,SFTP:22,FTP:21,WEBDAV:80,WEBDAVS:443}[this.value]||445">
          <option value="SMB">SMB (Mac / Windows / NAS)</option>
          <option value="SFTP">SFTP (SSH)</option>
          <option value="WEBDAV">WebDAV</option>
          <option value="WEBDAVS">WebDAV (HTTPS)</option>
          <option value="FTP">FTP</option>
        </select>
      </div>
      <div>
        <label>連接埠</label>
        <input id="srv-port" type="number" value="445">
      </div>
    </div>
    <label>主機位址或 IP（家裡或 Tailscale 100.x IP 都可以）</label>
    <input id="srv-host" placeholder="例如：192.168.0.x 或 100.x.x.x">
    <label>共享資料夾路徑（選填，可留空）</label>
    <input id="srv-path" placeholder="例如：/Movies">
    <label>帳號</label>
    <input id="srv-user" autocomplete="username">
    <label>密碼（只存在電視安全區，不會寫入紀錄檔）</label>
    <input id="srv-pass" type="password" autocomplete="current-password">
    <button onclick="sendForm('/api/server',{name:v('srv-name'),protocol:v('srv-proto'),host:v('srv-host'),port:v('srv-port'),path:v('srv-path'),username:v('srv-user'),password:v('srv-pass')},'srv-msg')">儲存到電視</button>
    <div id="srv-msg" class="msg"></div>
  </div>

  <div class="card">
    <h2>2. 推播網址到電視立即播放</h2>
    <label>影片網址（http / https / rtsp / m3u8 / smb）</label>
    <input id="play-url" placeholder="貼上影片或串流網址">
    <label>標題（選填）</label>
    <input id="play-title" placeholder="例如：測試影片">
    <button onclick="sendForm('/api/play',{url:v('play-url'),title:v('play-title')},'play-msg')">立刻在電視播</button>
    <div id="play-msg" class="msg"></div>
  </div>

  <div class="card">
    <h2>3. 新增 IPTV M3U 訂閱</h2>
    <label>清單名稱</label>
    <input id="iptv-name" placeholder="例如：新聞與電影頻道">
    <label>M3U / M3U8 訂閱網址</label>
    <input id="iptv-url" placeholder="https://...">
    <button onclick="sendForm('/api/iptv',{name:v('iptv-name'),url:v('iptv-url')},'iptv-msg')">新增訂閱</button>
    <div id="iptv-msg" class="msg"></div>
  </div>
</div>
<script>
function v(id){ return document.getElementById(id).value.trim(); }
async function sendForm(url, data, msgId){
  const el = document.getElementById(msgId);
  el.textContent = '傳送中…';
  data.pin = v('pin');
  const body = new URLSearchParams(data);
  try {
    const res = await fetch(url, {method:'POST', headers:{'Content-Type':'application/x-www-form-urlencoded'}, body});
    const j = await res.json();
    el.style.color = j.ok ? '#86efac' : '#fca5a5';
    el.textContent = j.ok ? j.message : (j.error || '失敗');
  } catch(e) {
    el.style.color = '#fca5a5';
    el.textContent = '連線失敗，請確認電視畫面還開著掃碼視窗';
  }
}
</script>
</body>
</html>
        """.trimIndent()
    }
}
