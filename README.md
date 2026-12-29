# DuoPlayer for Google TV (Android)

開源的 **Google TV／Android 電視與行動版播放器**：整合 **GitHub 全球免費電視 IPTV 清單（12,700+ 台）**、**SMB2/3／SFTP／FTP／WebDAV／Tailscale 區網與外網串流**、**2x–32x 快轉倒轉**、**手機掃碼免遙控打字**，以及 10 呎大螢幕 D-Pad 焦點介面。

> An open-source Google TV & Android video player powered by **LibVLC 3.7.8** and **Jetpack Compose**, featuring 12,000+ publicly curated global free-TV IPTV channels, SMB3/SFTP/WebDAV/Tailscale streaming, 2x–32x trick-play fast-forward, and Phone-to-TV QR setup.

## 下載安裝 Download APK
直接到 **[Releases](https://github.com/mickyyang-1407/duo-player-tv/releases/tag/v1.0.4)** 下載 `DuoPlayer-TV-v1.0.4.apk`（支援 Android 10／API 29 以上，`armeabi-v7a`、`arm64-v8a`、`x86_64` 三架構萬用包）。

## 特色 Features
- **全球免費電視 IPTV（內建離線快取＋即時搜尋）**
  - **德國新聞精選（17 台）**：`DW Deutsch`、`DW Deutsch+`、`n-tv`、`ZDFinfo`、`DW English`、`Das Erste HD`、`ZDF`、`3sat`、`arte HD` 等
  - **GitHub 兩大公開清單（共 7 份來源）**：`Free-TV/IPTV`（2,196 台精選免費頻道）、`iptv-org` 全球依國家分類（12,717 台）、全球新聞（1,065 台），以及德／台／日／美專屬清單
  - 國家分類優先排序（`Germany`、`Austria`、`Switzerland`、`Taiwan`、`Japan`、`United States` 等），並支援一鍵「線上更新」
- **專為電視遙控器設計的輸入邏輯**
  - 方向鍵移動到搜尋框或網址框時**不會自動跳出鍵盤**，按下 **OK／Enter** 才彈出輸入視窗與鍵盤
  - 播放中隱藏控制列時，按 **OK** 只叫出控制列、不誤停影片；按 **左／右** 快退／快進 15 秒
- **2x / 4x / 8x / 16x / 32x 快轉與倒轉**
  - 控制列與遙控器快轉／倒轉鍵皆可循環切換 `2x → 4x → 8x → 16x → 32x → 1x`（`8x` 以上自動靜音跳格快轉，按 **OK** 立即恢復正常播放）
  - 倍速抽屜內建 `-5分 / -1分 / +1分 / +5分 / +10分` 快速跳躍與 A-B 段落重複
- **手機掃碼新增伺服器（免遙控器打字）**
  - 電視打開「**手機掃碼新增**」→ iPhone／Android 手機掃 QR 碼即可填寫 **SMB / SFTP / WebDAV / FTP**（含 **Tailscale `100.x` IP**）、自訂 M3U 或推播影片網址
  - 全程受 4 位數驗證碼保護，密碼以 **Android Keystore AES-256-GCM** 加密儲存，關閉視窗即停止區域網路服務
- **影音與緩衝調校**
  - 預設強制開啟 MediaCodec 硬體解碼、區網預設 `500 ms` 低延遲起播（可調 `300ms / 500ms / 1.2s / 3.0s`）
  - 一鍵切換畫面比例：**原比例／滿版無黑邊／拉伸滿版**
  - 內建 10 段 EQ 預設、200% 音量增強、字幕延遲微調與自動掛載同資料夾 `.srt`/`.ass` 字幕

## 畫面預覽 Screenshots（實拍於 TCL 75 吋 Google TV）
| 首頁與遙控器焦點 | 全球 12,717 台（依國家分類） |
|---|---|
| ![Home](docs/screenshots/01-tv-home.jpg) | ![Global IPTV](docs/screenshots/02-iptv-global.jpg) |

| Free-TV 精選 2,196 台 | 德國 n-tv 直播實拍 |
|---|---|
| ![Free-TV](docs/screenshots/03-iptv-freetv.jpg) | ![Live n-tv](docs/screenshots/04-live-ntv.jpg) |

| 8x 快轉與底部控制列 |
|---|
| ![Fast Forward 8x](docs/screenshots/05-fast-forward.jpg) |

## 安裝到 Google TV Sideload Guide
### 方式一：ADB 無線安裝
1. 電視進 **設定 → 系統 → 關於 → 連按 7 次「Android TV 作業系統版本」** 開啟開發人員選項
2. 開啟 **網路偵錯／無線偵錯**
3. 在電腦執行：
   ```bash
   adb connect <電視IP>:5555
   adb install -r DuoPlayer-TV-v1.0.4.apk
   ```

### 方式二：USB 隨身碟安裝
把 APK 複製到隨身碟插上電視，用電視上的檔案管理員點開安裝即可

## 自行編譯 Build from Source
需求：JDK 21、Android SDK（`compileSdk = 37`, `targetSdk = 36`, `minSdk = 29`）
```bash
echo "sdk.dir=/path/to/Android/sdk" > local.properties
./gradlew :core:test :app:assembleDebug
```

## 授權與免責聲明 Licenses & Disclaimer
- 本專案原始碼採 [MIT License](LICENSE)；播放核心動態連結 **LibVLC 3.7.8（LGPL-2.1+）**，二維碼使用 **ZXing（Apache-2.0）**，詳見 [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)
- 本專案不託管或散佈任何影音串流內容；內建的 M3U 清單均連向 GitHub 公開開源專案（`iptv-org/iptv`、`Free-TV/IPTV`）與各電視台公開直播位址，可用性依各地區網路環境而異
- 姊妹專案（iPhone Duo／iOS 版）：[mickyyang-1407/duo-player](https://github.com/mickyyang-1407/duo-player)
