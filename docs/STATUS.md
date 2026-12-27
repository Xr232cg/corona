<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目前版本**：`0.2.5-phase2`
- **目前階段**：Phase 2（鎖定三星原生 `OPEN_MEDIA_OUTPUT` 廣播並完成實驗分支清理，已通過 `assembleDebug`）
- **最後驗證裝置**：Samsung Galaxy A56 5G（ADB 已驗證 `OPEN_MEDIA_OUTPUT` 可彈出原生 `MediaOutputWindow`）

## 已完成項目
- [x] Phase 1 問題修正與 Phase 2 媒體／通知核心、展開高度自適應、全功能獨立開關、設定頁分區重構與多媒體 App 切換同步修復。
- [x] **鎖定三星原生媒體輸出面板（`OPEN_MEDIA_OUTPUT`）並清理實驗分支**：
  - 刪除實驗性透明中繼 Activity `services/OutputSwitcherActivity.kt`，並從 `AndroidManifest.xml` 移除對應註冊。
  - `island/DynamicIslandView.kt` 的 `openSystemAudioOutputPanel()` 收斂為直接發送 `com.android.systemui.action.OPEN_MEDIA_OUTPUT`（`setPackage("com.android.systemui")`、`extra_cp_package`、`extra_isOccluded = false`、`extra_from = 60`），並保留 `Settings.Panel.ACTION_VOLUME` 與 `AudioManager.adjustStreamVolume(..., FLAG_SHOW_UI)` 作為保底。
  - `services/ShizukuBridge.kt` 的 `launchMediaOutputViaShizuku()` 同步改送 `OPEN_MEDIA_OUTPUT`，並於 `execViaShizuku()` 的 `finally` 確實關閉 `inputStream`、`outputStream`、`errorStream` 及呼叫 `process.destroy()`。

## 驗證方式
- 執行 `.\gradlew.bat assembleDebug`（搭配 Android Studio JBR）編譯通過，`BUILD SUCCESSFUL`。

## 下一步（實機驗證與進入 Phase 3）
1. 在 Galaxy A56 5G 實機確認點擊媒體展開卡片右上角「輸出／聲音」按鍵能直接彈出三星原生 `MediaOutputWindow`。
2. 進入 **Phase 3**：Priority Queue、Split Island、進行中活動解析（通話、計時器、導航、外送、下載）、系統硬體狀態回饋、Energy Ring 與 Edge Lighting。

## 已知問題 / 待辦備忘
- `DynamicIslandView.kt` 中 `MODE_BACKGROUND_ACTIVITY_START_ALLOWED` 在 API 36 有 deprecation warning（功能正常，後續可視需要改用 `MODE_BACKGROUND_ACTIVITY_START_ALLOW_ALWAYS`）。
- 產生專案文字快照（`digest.txt`）時，部分 UTF-8 檔案因 Windows 預設 `cp950` 編碼出現讀取錯誤；後續讀取或打包請統一指定 UTF-8。
