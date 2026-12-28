<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目前版本**：`0.3.6-phase3f`（`versionCode = 5`）
- **目前階段**：Phase 3F（三模式媒體輸出面板、App 通知黑白名單與系統通知修復、回覆鍵盤重試機制、計時器時基修正與 Quick Share 進度、通知互動手勢、精簡系統事件膠囊、0.3.5-phase3e 瑕疵修復已完成；待釋放記憶體後執行 `assembleDebug` 驗證）
- **最後驗證裝置**：Samsung Galaxy A56 5G（待實機驗證 Phase 3F）

## 已完成項目
- [x] Phase 1–3B.1 核心功能（動態島、媒體控制、通知與 `RemoteInput`、進行中活動解析、Priority Queue、Split Island、硬體回饋、`SpringAnimation`、智慧避讓、前相機孔安全區、模糊封面、中英雙語即時切換、Energy Ring、Edge Lighting）。
- [x] **任務 1：計時器深層解析補強**（`island/ActivityParser.kt`）：
  - `parseFromRemoteViews()` 優先使用 `createPackageContext(pkg, CONTEXT_IGNORE_SECURITY)` inflate（失敗退回本體 `context`），若 `bigContentView` / `contentView` / `headsUpContentView` 皆空則透過 `Notification.Builder.recoverBuilder()` 嘗試取得候選視圖。
  - 過濾隱藏佔位節點（`visibility != View.VISIBLE`），掃描全部 `Chronometer` 與可見 `TextView` 不提早中斷。
  - 補充 `CLOCK_PACKAGES` 在 `usesChronometer == false` 時對 `notification.when > now + 2000L` 的檢查。
  - 倒數超時安全防護，並於 `CoronaTimer` Log 清楚印出實際資料來源、`pkgContext`/`recoverBuilder` 例外與 `actions` 資訊。
- [x] **任務 2：Heads-up 抑制排查與補強**（`services/ShizukuBridge.kt`、`services/UnifiedAccessibilityService.kt`、`ui/FeaturesTab.kt`）：
  - `setHeadsUpEnabled()` 寫入後立即回讀驗證並記錄 `CoronaHeadsUp` Log；若 `Settings.Global.putInt` 失敗但已授權 Shizuku，自動 fallback 執行 `settings put global heads_up_notifications_enabled 0/1`。
  - `FeaturesTab.kt` 補上 One UI 精簡彈出與個別分類說明，以及跳轉系統通知設定的快捷按鈕。
- [x] **任務 3：支援 Discord / LINE / Instagram 通話中狀態**（`island/ActivityParser.kt`、`services/UnifiedNotificationListener.kt`）：
  - 鎖定 `com.discord`、`jp.naver.line.android`、`com.instagram.android`，擴充通話語意／動作關鍵字與 `SEMANTIC_ACTION_CALL` 判斷。
  - 通話類型若無 `Chronometer` 但有 `notification.when > 0L`，以 `when` 作為正計時起點。
  - 新增 `CoronaCall` 診斷 Log。
- [x] **任務 4：通用通知互動按鍵轉發（`notification.actions` 全量鏡像）**：
  - `core/model/IslandActivity.kt` 新增 `IslandAction`，並於 `IslandActivity` 與 `NotificationPayload` 新增 `actions: List<IslandAction>`。
  - `island/ActivityParser.kt` 新增 `extractActions()`，`UnifiedNotificationListener.kt` 與 `ActivityParser.kt` 共用全量轉換。
  - `island/DynamicIslandView.kt` 於 `notifLayout` 與 `activityExpandedLayout` 新增橫向可捲動膠囊按鈕列（有 `remoteInput` 時綁定回覆輸入列；否則以 `sendPendingIntent()` 觸發）。
- [x] **任務 5：移除快捷工具列並重設膠囊手勢**：
  - 刪除 `island/IslandQuickActions.kt`、`AndroidManifest.xml` 移除 `ACCESS_NOTIFICATION_POLICY`、移除 `quickActionsEnabled` 與 `DisplayMode.QUICK_ACTIONS`。
  - `DynamicIslandView.kt` 與 `UnifiedAccessibilityService.kt` 新增收合態垂直下拉（`deltaY > 24dp && abs(deltaY) > abs(deltaX) * 1.3f`）觸發 `GLOBAL_ACTION_NOTIFICATIONS` 開啟系統通知欄。
  - `IslandConfigStore.kt` 與 `FeaturesTab.kt` 新增 `islandLongPressAction`（`OPEN_APP` / `PRIMARY_ACTION` / `NONE`）。
- [x] 版本號更新為 `versionCode = 3`、`versionName = "0.3.4-phase3d"`，並更新 `docs/ARCHITECTURE.md`。
- [x] **Batch B / Phase 3E（`0.3.5-phase3e`，`versionCode = 4`）**：
  - **新增檔案**：
    - `island/MediaWaveSeekBar.kt`：支援 `WAVE`（動態正弦波形、暫停平滑拉平）與 `PILL`（加粗發光圓條）的可拖曳進度條，`onDraw()` 零配置且相容 `animator_duration_scale == 0`。
    - `island/IslandEffectViews.kt`：`UnlockAnimView`（四角掃描框／翠綠打勾微彈解鎖動畫）、`AssistantWaveformView`（`LISTENING` / `SPEAKING` 多波段彩條波形）、`RecordingDotView`（錄音紅點脈動）。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 4`、`versionName = "0.3.5-phase3e"`。
    - `core/model/IslandActivity.kt`：新增 `ActivityType.RECORDING`（優先級 90，強調色 `#FF453A`）。
    - `core/bus/CoronaEventBus.kt`：新增 `UnlockAnimState`、`AssistantWaveState`、`systemRecordingActive`。
    - `core/data/IslandConfigStore.kt`：新增 `accentColorMode`、`customAccentColor`、`capsuleBorderGlowEnabled`、`mediaProgressStyle`、`idleTapBounceEnabled`、`unlockAnimEnabled`、`assistantWaveformEnabled`，並擴充 `islandLongPressAction` 支援 `VOICE_ASSISTANT`。
    - `island/ActivityParser.kt`：辨識三星語音錄製、Google Recorder 及其他進行中錄音通知，保留計時與動作按鍵。
    - `services/SystemEventReceiver.kt`：註冊 `Intent.ACTION_USER_PRESENT` 觸發 `UNLOCKED` 動畫。
    - `services/UnifiedAccessibilityService.kt`：監聽 `AudioRecordingCallback` / `AudioPlaybackCallback`（不搶佔麥克風）、長按啟動語音助理（含 `25s` 逾時與 `2.5s` 靜止收起）、生物辨識視窗防抖與逾時偵測。
    - `island/DynamicIslandView.kt`：修正通知展開排版（緊貼挖孔安全區、左 `36dp` 圓角圖示 + 右兩行排版與圓形關閉鈕）、統一 `makePillActionButton()` / `makeCircleIconButton()` / `makeCircleTextButton()` 半透明底圖與 Ripple/縮放微回饋、整合 `MediaWaveSeekBar`、背景輕量抽樣 `albumArt` 強調色與外框微光描邊、媒體收合右側獨立播放/暫停點擊、閒置點擊果凍回彈、`UNLOCK_ANIM` / `ASSISTANT_WAVE` 覆蓋態、`RecordingDotView` 與無通知系統錄音提示。
    - `ui/AppearanceTab.kt`、`ui/FeaturesTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增雙語設定介面（色彩來源與 8 色票、外框微光、進度條樣式、微互動與特效開關、長按 `VOICE_ASSISTANT` 選項）。
    - `docs/ARCHITECTURE.md`：補列 `MediaWaveSeekBar.kt`、`IslandEffectViews.kt`。

- [x] **Phase 3F（`0.3.6-phase3f`，`versionCode = 5`）**：
  - **新增檔案**：
    - `services/OutputSwitcherActivity.kt`：透明無轉場 Activity（API 34+ 使用 `overrideActivityTransition` 避開 deprecated），呼叫 `MediaRouter2.showSystemOutputSwitcher()`，失敗依序退回 `ACTION_VOLUME` → 浮動音量條。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 5`、`versionName = "0.3.6-phase3f"`。
    - `AndroidManifest.xml`：註冊 `OutputSwitcherActivity` 並新增 `QUERY_ALL_PACKAGES`（僅供側載自用列出無啟動圖示之系統套件如 `android`，**若上架 Google Play 須改用 `<queries>`**）。
    - `core/data/IslandConfigStore.kt`：新增 `mediaOutputMode`、`notifFilterMode`、`notifFilterPackages`、`notifFilterIncludeSystem`、`notifFilterProtectCritical`、`notifTapAnywhereToClose`、`notifTapCloseScope`、`notifSwipeUpCollapse`、`notifSwipeHorizontalDismiss`、`notifSwipeDismissFromSystem`、`compactSystemEventsEnabled`。
    - `core/bus/CoronaEventBus.kt`：`NotificationPayload` 新增 `isClearable`，並新增 `@Volatile var latestConfig: IslandConfig` 供 `UnifiedNotificationListener` 同步讀取過濾設定。
    - `island/MiniMediaStatusView.kt`：移除 `onDraw()` 內每幀 `Settings.Global.getFloat(...)` IPC 查詢，改用 `cachedAnimScale`。
    - `island/ActivityParser.kt`：新增 `parseWithActions()` 避免重複呼叫 `extractActions()`；收緊 `notification.when` 回退（排除 `< 5000ms` 建立時間戳與未帶 `EXTRA_SHOW_CHRONOMETER` 之系統時間）；`RemoteViews` 掃描明確跳過 `TextClock`、忽略佔位 `"00:00"` `Chronometer`；加入 `com.samsung.android.app.sharelive` 與 Quick Share 關鍵字及下載百分比正則回退；強化 `CoronaTimer` Log（`EXTRAS_CHRONO` / `RV_CHRONO` / `RV_TEXT` / `WHEN_FALLBACK` / `REJECTED`）。
    - `services/UnifiedNotificationListener.kt`：套用黑白名單與 `CALL`/`TIMER`/`RECORDING` 保護、放行具實質內容或按鈕之 `android`/USB 通知、新增 `CoronaNotifSkip` 診斷 Log、帶入 `sbn.isClearable`。
    - `services/UnifiedAccessibilityService.kt`：修正回覆輸入視窗旗標（清除 `FLAG_NOT_FOCUSABLE` / `FLAG_ALT_FOCUSABLE_IM` / `FLAG_LOCAL_FOCUS_MODE`、保留 `FLAG_NOT_TOUCH_MODAL`、設定 `SOFT_INPUT_STATE_ALWAYS_VISIBLE | SOFT_INPUT_ADJUST_PAN`）；新增 `wasKeyguardLockedAtBioStart` 防止 App 內生物辨識取消誤觸解鎖綠勾；同步更新 `CoronaEventBus.latestConfig`。
    - `island/DynamicIslandView.kt`：
      - `openSystemAudioOutputPanel()` 支援 `SAMSUNG_DIRECT` / `SYSTEM_SWITCHER` / `SAMSUNG_SHIZUKU` 三模式。
      - 回覆模式改用 `requestReplyKeyboard()`（最多 6 次 `50ms` 重試）+ `onWindowFocusChanged()` + `WindowInsetsControllerCompat` / `SHOW_IMPLICIT` + `CoronaIme` Log；回覆期間暫存新通知不中斷輸入。
      - 通知展開互動手勢獨立開關（`notifTapAnywhereToClose`、`notifTapCloseScope`、`notifSwipeUpCollapse`、`notifSwipeHorizontalDismiss` + 水平按鈕列觸控仲裁、`notifSwipeDismissFromSystem` + `isClearable` 檢查）。
      - 新增精簡三欄式 `compactToastRow` 與 `compactUnlockRow`（`compactSystemEventsEnabled`）。
      - `updateUnlockAnimState()` 排除 `DisplayMode.NOTIFICATION`；`bindMediaViews()` 無封面時重設 `dynamicAccentColor = #0A84FF`。
    - `ui/FeaturesTab.kt`、`ui/AppearanceTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增媒體輸出模式、App 通知過濾（含搜尋／系統 App 勾選 Dialog）、通知互動手勢與精簡系統事件膠囊設定。
    - `docs/ARCHITECTURE.md`：補列 `OutputSwitcherActivity.kt`。

## 驗證方式
- 嘗試執行 `.\gradlew.bat assembleDebug --no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx768m" "-Pkotlin.compiler.execution.strategy=in-process"`（及 `-Xmx512m -XX:+UseSerialGC`），但本機 Windows 系統虛擬記憶體／分頁檔目前空間不足（`DOS error 1455` / `Could not reserve enough space for object heap`），Gradle Daemon 無法啟動。程式碼已全部寫入完成，請於釋放系統記憶體後重新執行上述指令確認 `BUILD SUCCESSFUL`。

## 下一步（實機驗證與進入 Phase 4）
1. 在 Galaxy A56 5G 實機驗證 Phase 3E：
   - 通知展開排版、圓角圖示、動作按鈕底圖與按壓回饋。
   - `MediaWaveSeekBar` 兩種風格（`WAVE` / `PILL`）拖曳與播放／暫停過渡、媒體收合右側點擊暫停／播放。
   - 動態封面取色、自選色票與膠囊外框微光描邊。
   - 閒置點擊回彈動畫、臉部／指紋掃描與 `ACTION_USER_PRESENT` 解鎖動畫（確認不打斷通話與回覆）。
   - 三星語音錄製 / Google Recorder 錄音紅點計時、長按膠囊叫出語音助理與 `LISTENING` / `SPEAKING` 波形切換。
2. 確認無誤後進入 **Phase 4**：單手扇形選單核心（`EdgeHandleView`、`PieMenuView`、`ActionRegistry`、`PiePauseTileService`）。

## 已知問題 / 待辦備忘
- Windows 開發機記憶體分頁檔偏小，若直接執行 `.\gradlew.bat assembleDebug` 發生 Kotlin daemon / Dex 記憶體不足（DOS error 1455），可加上 `--no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx768m" "-Pkotlin.compiler.execution.strategy=in-process"`。
- `EnergyRingView` 目前仍與動態島總開關（`islandEnabled`）及智慧避讓耦合。
