# Security Policy

- Server passwords are encrypted using Android Keystore (`AES/GCM/NoPadding`, 256-bit) and excluded from `duo_player_state.json`.
- Sensitive URLs, passwords, and `Authorization` headers are redacted in error messages via `HostUtils.redactSensitiveLog`.
- Phone-to-TV setup server enforces a 4-digit PIN (`HTTP 403` on mismatch), accepts only form-encoded local mutations, and stops immediately when dismissed.
- If you discover a security issue, please open a private report or GitHub Security Advisory on this repository.
