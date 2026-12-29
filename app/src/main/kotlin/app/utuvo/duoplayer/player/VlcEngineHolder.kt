package app.utuvo.duoplayer.player

import android.content.Context
import app.utuvo.duoplayer.core.HostUtils
import org.videolan.libvlc.Dialog
import org.videolan.libvlc.LibVLC
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-wide LibVLC holder with one-shot dialog credential injection and redacted error capture.
 */
object VlcEngineHolder {
    @Volatile
    private var instance: LibVLC? = null
    @Volatile
    private var currentCachingMs: Int = 1500
    @Volatile
    private var currentHwDecode: Boolean = true

    @Volatile
    var pendingUsername: String = ""
    @Volatile
    var pendingPassword: String = ""
    @Volatile
    var lastError: String? = null
    private val loginAttempted = AtomicBoolean(false)

    fun get(context: Context, cachingMs: Int = currentCachingMs, hwDecode: Boolean = currentHwDecode): LibVLC {
        val existing = instance
        if (existing != null && cachingMs == currentCachingMs && hwDecode == currentHwDecode) {
            return existing
        }
        synchronized(this) {
            val recheck = instance
            if (recheck != null && cachingMs == currentCachingMs && hwDecode == currentHwDecode) {
                return recheck
            }
            val options = ArrayList<String>().apply {
                add("--network-caching=${cachingMs.coerceIn(250, 8000)}")
                add("--file-caching=300")
                add("--live-caching=${cachingMs.coerceIn(300, 8000)}")
                add("--drop-late-frames")
                add("--skip-frames")
                add("--avcodec-fast")
                add("--clock-jitter=0")
            }
            val vlc = runCatching {
                LibVLC(context.applicationContext, options)
            }.getOrElse {
                // Fallback to default LibVLC options if a device build rejects custom flags.
                LibVLC(context.applicationContext)
            }
            Dialog.setCallbacks(
                vlc,
                object : Dialog.Callbacks {
                    override fun onDisplay(dialog: Dialog.ErrorMessage) {
                        val safe = HostUtils.redactSensitiveLog("${dialog.title}: ${dialog.text}")
                        lastError = safe
                        dialog.dismiss()
                    }

                    override fun onDisplay(dialog: Dialog.LoginDialog) {
                        // Inject stored credentials once per active session to prevent infinite retry loops.
                        val user = pendingUsername
                        val pass = pendingPassword
                        if (user.isNotBlank() && loginAttempted.compareAndSet(false, true)) {
                            dialog.postLogin(user, pass, false)
                        } else {
                            lastError = "帳號或密碼驗證失敗，請檢查伺服器設定"
                            dialog.dismiss()
                        }
                    }

                    override fun onDisplay(dialog: Dialog.QuestionDialog) {
                        // Auto-accept first-time SFTP host key prompts so TV users aren't blocked.
                        val text = dialog.text.orEmpty().lowercase()
                        if (text.contains("host") || text.contains("key") || text.contains("fingerprint") || text.contains("trust")) {
                            dialog.postAction(1)
                        } else {
                            dialog.dismiss()
                        }
                    }

                    override fun onDisplay(dialog: Dialog.ProgressDialog) {}
                    override fun onCanceled(dialog: Dialog) {}
                    override fun onProgressUpdate(dialog: Dialog.ProgressDialog) {}
                },
            )
            instance?.let { old ->
                runCatching { Dialog.setCallbacks(old, null) }
            }
            currentCachingMs = cachingMs
            currentHwDecode = hwDecode
            instance = vlc
            return vlc
        }
    }

    fun prepareCredentials(username: String, password: String?) {
        pendingUsername = username
        pendingPassword = password.orEmpty()
        lastError = null
        loginAttempted.set(false)
    }

    fun clearCredentials() {
        pendingUsername = ""
        pendingPassword = ""
        loginAttempted.set(false)
    }
}
