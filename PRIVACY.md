# Privacy Policy

DuoPlayer for Google TV / Android respects your privacy.

- **No tracking or ads**: The app does not collect analytics, telemetry, advertising IDs, or personal data, and never contacts any developer-owned backend server.
- **Credentials stay on your device**: SMB, SFTP, FTP, and WebDAV passwords are encrypted exclusively with an **Android Keystore AES-256-GCM** key (`SecretVault`) and stored in app-private storage with `android:allowBackup="false"`. Passwords are never written to plain JSON files, logs, or exports.
- **Local Phone-to-TV QR Setup**: The temporary local HTTP setup server starts only while the QR dialog is open, requires a freshly generated 4-digit PIN for every action, binds locally on your LAN/Tailscale interface, and shuts down immediately when the dialog closes.
- **Third-party streams**: When you open a remote IPTV stream or M3U playlist URL, your TV connects directly to that broadcaster or GitHub-hosted playlist URL.
