<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目前版本**：`0.5.0-phase4b`（`versionCode = 9`）
- **目前階段**：Phase 4B（`SurfaceStyle` 三風格架構 `MINIMAL` / `FROSTED_GLASS` / `RETRO_3D`、33 枚統一圓角幾何圖示、Pie 幾何／渲染重構、動態島材質／下拉與狀態膠囊／勿擾連動、4-Tab UI 整併已完成並通過 `assembleDebug`）
- **最後驗證裝置**：Samsung Galaxy A56 5G（待實機驗證 Phase 4B）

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
    - `ui/FeaturesTab.kt`、`ui/AppearanceTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增媒體輸出模式、App 通知過濾（含搜尋／系統 App 勾選 Dialog，使用 `PackageManager.GET_META_DATA`）、通知互動手勢與精簡系統事件膠囊設定。
    - `docs/ARCHITECTURE.md`：補列 `OutputSwitcherActivity.kt`。

- [x] **Phase 3G（`0.3.7-phase3g`，`versionCode = 6`）**：
  - `app/build.gradle.kts`：更新 `versionCode = 6`、`versionName = "0.3.7-phase3g"`。
  - `services/ShizukuBridge.kt`：拆清 `WRITE_SECURE_SETTINGS`（新增零副作用主動寫回測試 `verifyWriteSecureSettingsActive()`）與 `ShizukuStatus`（`NOT_INSTALLED` / `BINDER_DEAD` / `NOT_AUTHORIZED` / `AUTHORIZED` + `statusFlow`）；統一管理 Binder / 權限監聽並於各種結果與例外確實重設請求旗標，支援隨時重試授權與 `openShizukuApp()`。
  - `core/data/IslandConfigStore.kt`：新增 `mediaRightTapPlayPauseEnabled`（預設 `true`）與 `mediaBlurRadius`（預設 `48f`，範圍 `0..100`）。
  - `island/ActivityParser.kt`：於 `collectViews()` 明確跳過 `DateTimeView`、`TextClock` 與資源 ID 為 `time`/`header_time`/`when` 之 `TextView`；嚴格限制僅 `EXTRA_SHOW_CHRONOMETER == true` 時才採用 `notification.when`；`Chronometer.base` 嚴格使用 `elapsedRealtime` 時基；文字正則優先匹配 `HH:MM:SS` 並排除目前系統時刻與時刻語境；補齊 Quick Share 多套件（`sharelive`、`aware.service`、`allshare.service.fileshare`、`gms`）與四層進度回退（Extras / 文字 `%`·容量比·檔案數 / `ProgressBar` / 標題回退 `#0A84FF`）及 `CoronaQuickShare`、`CoronaTimer` 詳細 Log。
  - `services/UnifiedNotificationListener.kt`：將 Quick Share / 進度條 / 關鍵活動前置放行於 `IMPORTANCE_DEFAULT`、`FLAG_ONLY_ALERT_ONCE`、黑名單與 `(title, text)` 去重之前，確保進度更新即時 `upsertActivity()`。
  - `res/xml/accessibility_service_config.xml`、`services/SystemEventReceiver.kt`、`services/UnifiedAccessibilityService.kt`：啟用 `typeWindowStateChanged|typeWindowsChanged|typeViewClicked` 與 `canRetrieveWindowContent="true"`；監聽 `ACTION_SCREEN_OFF`；建立生物辨識防抖狀態機（`15s` 逾時、`400ms` 寬限期、鎖屏僅認 `ACTION_USER_PRESENT`/解鎖轉換、App 內偵測取消點擊不誤播綠勾、保護 `UNLOCKED` 停留 `1250ms`）與 `CoronaBiometric` Log。
  - `island/IslandEffectViews.kt`：`UnlockAnimView` 重構 `650ms` 兩段式 `UNLOCKED` 動畫（先取消並歸零 `progress`，`0..0.35` 翠綠圓底微彈、`0.35..1.0` 白色打勾），關閉動畫時直接繪製完整綠勾。
  - `island/DynamicIslandView.kt`：支援 `mediaRightTapPlayPauseEnabled` 切換與 `mediaBlurRadius` 即時模糊（`<= 1f` 設為 `null`）；確保 `compactUnlockRow` 清楚顯示 `22dp × 22dp` `UnlockAnimView` 綠勾；`updateUnlockAnimState()` 允許重新觸發 `UNLOCKED`。
  - `ui/FeaturesTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml`：新增雙列權限狀態（驗證 ADB 權限 / 透過 Shizuku 授權可重試 / 開啟 Shizuku / 重新整理狀態）、收合右側點擊播放開關與封面模糊程度滑桿。

- [x] **Phase 4A（`0.4.0-phase4a`，`versionCode = 7`）**：
  - **新增檔案**：
    - `core/model/PieModels.kt`：三模組完整資料模型（`PieSide`、`PieImeMode`、`Layer1ExpandBehavior`、`MenuTriggerMode`、`PieSlotType`、`PieActionId`、`OuterSliderType`、`SliderVisibilityMode`、`PieSlotItem`、`PieSubMenu`、`OuterSliderItem`、`PieGlobalSettings`、`PieConfig.default()`）。
    - `core/data/PieConfigStore.kt`：獨立 DataStore（`corona_pie_settings`），使用 `org.json` 安全序列化／反序列化。
    - `pie/ActionRegistry.kt`：封裝 15 個核心系統／媒體動作執行與 `OuterSliderController`（亮度 `WRITE_SETTINGS`、媒體／通話／鈴聲／鬧鐘音量精準讀寫與情境可見性判斷）。
    - `pie/EdgeHandleView.kt`：左右邊緣觸控把手（API 29+ `systemGestureExclusionRects` 防 One UI 返回衝突、連續拖曳交接 `rawX`/`rawY`、`onDraw()` 零配置）。
    - `pie/PieMenuView.kt`：全螢幕 `TYPE_ACCESSIBILITY_OVERLAY`（平時 `View.GONE`）、164° 扇形三層幾何（死區／第一層輪盤／第二層同心選單環／最多 3 條外圈調整環）、`DIM`/`HIDE` 表現、`DWELL` 防誤觸與 `RELEASE_TO_LOCK` 鎖定點擊、外圈 `Slider Lock`（含 `3°` 緩衝）、黑底 Tooltip 膠囊、`cachedAnimScale` 與 `onDraw()` 零配置。
    - `services/PiePauseTileService.kt`：Quick Settings 一鍵暫停／恢復單手輪盤圖塊。
    - `ui/pie/PieTab.kt`、`ui/pie/PieWheelEditor.kt`、`ui/pie/PieMenusEditor.kt`、`ui/pie/PieOuterRingEditor.kt`：完整獨立編輯器（把手與互動／輪盤即時預覽與排序／選單庫 CRUD／外圈調整環排序與 `WRITE_SETTINGS` 授權引導）。
  - **修改檔案**：
    - `app/build.gradle.kts`：更新 `versionCode = 7`、`versionName = "0.4.0-phase4a"`。
    - `AndroidManifest.xml`：新增 `WRITE_SETTINGS` 與註冊 `PiePauseTileService`。
    - `core/bus/CoronaEventBus.kt`：新增 `piePaused`、`imeVisible`、`imeHeightPx`。
    - `services/UnifiedAccessibilityService.kt`：嚴格 Z-Order（`EdgeHandleView` L/R → 動態島層 → `PieMenuView`）、IME 偵測與 `SHIFT_UP`/`HIDE`/`IGNORE` 避讓、全域避讓同步與釋放。
    - `MainActivity.kt`：底部導覽列新增第 4 分頁「輪盤 / Pie」。
    - `res/values/strings.xml`、`res/values-zh-rTW/strings.xml`、`docs/ARCHITECTURE.md`：補齊全部雙語字串與專案結構說明。

- [x] **Phase 3H（`0.4.1-phase3h`，`versionCode = 8`）**：
  - **版本說明**：因先前已完成 `0.4.0-phase4a`（`versionCode = 7`），本輪於其上遞增為 `versionCode = 8`、`versionName = "0.4.1-phase3h"`，並完整保留 `pie/` 既有檔案未更動。
  - **任務 1（碼表／計時器）**：`island/ActivityParser.kt` 新增 `stopwatchAnchors` 合成正計時起算基準（允許 `00:00:00` 並防 Lap 跳秒）、補齊 `notification.actions` 恢復／暫停偵測、修正 `findSafeTimerTextMatch()` 全零漏洞、限制 `FILE_COUNT_REGEX` 需具檔案／數量語境、移除死碼 `formatNonBitmapExtras()`，並在 `CoronaTimer` 補印 `actions` / `rvTexts` / `isPaused` / `elapsedSec`。
  - **任務 2（Quick Share）**：`island/ActivityParser.kt`、`services/UnifiedNotificationListener.kt` 為進行中 Quick Share 補設 `indeterminate = true`、結束／失敗通知 `3000ms` 自動收合（依 `sbn.key` 獨立清除）、補掃 `headsUpContentView` 與 `recoverBuilder()`、收緊通用關鍵字、修正黑白名單不再被無條件繞過，並補強 `CoronaQuickShare` Log。
  - **任務 3（生物辨識與解鎖）**：`services/SystemEventReceiver.kt` 補註冊 `ACTION_SCREEN_ON`；`services/UnifiedAccessibilityService.kt` 修復 `400ms` 寬限期餓死（改為僅排程一次）、`triggerUnlockedAnim()` `1000L` 去重、`ACTION_SCREEN_OFF` 徹底重置至 `NONE`、偵測節流至 `150ms` 之後並收緊關鍵字、關閉開關立即清除殘留狀態、補強 `CoronaBiometric` 鎖屏視窗診斷 Log；`island/DynamicIslandView.kt` 與 `island/IslandEffectViews.kt` 移除重複 `UNLOCKED` 放行與未使用 import、補印阻擋 Log、補齊 `compactUnlockAnimView` 重設與 Toast 避讓 `UNLOCK_ANIM`/`ASSISTANT_WAVE`。
  - **任務 4（Shizuku 收斂）**：`MainActivity.kt`、`services/ShizukuBridge.kt`、`ui/FeaturesTab.kt`、`services/UnifiedAccessibilityService.kt` 移除重複的 `Shizuku.OnRequestPermissionResultListener` 與未使用的 `shizukuAvailable` / `permissionRequestInFlight`、`grantWriteSecureSettingsViaShizuku()` 改於 `Dispatchers.IO` 執行、重試／成功時清除過期 `verifyMessage`，並於 `ShizukuBridge.statusFlow` 變為 `AUTHORIZED` 時自動補觸發 Heads-up 抑制。
  - **任務 5（UI 邊角與維護）**：`island/DynamicIslandView.kt` 回覆中保留 `notifActionsContainer`、`miniMediaTouchArea` 旗標移至 listener 後並轉交長按、對齊收合列內距為 `8dp`、`forceIdleAndClose()` 補 `onOverlayCoveringCutoutChanged(false)`、補 `secondaryPillContainer.layoutParams = lp`；`ui/FeaturesTab.kt` 補齊子控制項停用條件並將 `splitPillSide` 改為 `FilledTonalButton`；`.gitignore` 補排除 `local.properties` 與 `repomix-output_*.md`。

- [x] **Phase 4B（`0.5.0-phase4b`，`versionCode = 9`）**：
  - **Batch 1（風格核心、圖示系統與共用 UI）**：
    - 新增 `core/model/SurfaceStyle.kt`（`MINIMAL` / `FROSTED_GLASS` / `RETRO_3D` 與 `SurfaceStyleCompat` 跨視窗模糊偵測、光影色票推算）。
    - 新增 `core/util/CoronaHaptics.kt`（API 31+ `VibratorManager` / API 33+ `USAGE_TOUCH`）並補上 `VIBRATE` 權限。
    - 新增 33 枚統一 `24×24` 圓角幾何向量圖示 `res/drawable/ic_corona_*.xml`；`pie/ActionRegistry.kt` 與 `OuterSliderController` 補齊 `iconRes()`。
    - 升級 `ui/Components.kt`（`CoronaSectionCard`、`CoronaSegmentedBar`、`CoronaSliderRow`、`CoronaColorSwatchRow`、`CoronaStylePickerRow`、`CoronaToggleRow`）。
  - **Batch 2（Pie 輪盤幾何與策略渲染重構）**：
    - 擴充 `core/model/PieModels.kt` 與 `core/data/PieConfigStore.kt`（風格、模糊半徑、Retro 3D 厚度、獨立環厚／間距／圓角／張角、配色與透明度，相容舊 JSON）。
    - 修復 `pie/EdgeHandleView.kt` 獨立視覺厚度 `handleBarThicknessDp`。
    - 新增 `pie/PieGeometry.kt`（`PieLayoutMetrics`、`buildRoundedSectorPath()`）與 `pie/PieSurfaceRenderer.kt`（三風格策略渲染器，`onDraw()` 零配置）。
    - 重構 `pie/PieMenuView.kt` 全面使用共用幾何／渲染器與 Hover 聚焦半透明。
  - **Batch 3（動態島材質、狀態膠囊、下拉與勿擾連動）**：
    - 擴充 `core/data/IslandConfigStore.kt`、`core/bus/CoronaEventBus.kt`（`DndState`、`SystemModeState`）。
    - 新增 `island/IslandSurfaceDecorator.kt`（`IslandCapsuleDrawable` 與按鈕／Retro 3D 按壓下沉回饋）。
    - 更新 `services/SystemEventReceiver.kt`（勿擾狀態廣播）、`services/UnifiedNotificationListener.kt`（`com.samsung.android.app.routines` 模式偵測與勿擾通知抑制）、`services/UnifiedAccessibilityService.kt`（`FLAG_BLUR_BEHIND` 動態模糊與即時收合清除、拖曳保護）。
    - 更新 `island/DynamicIslandView.kt`（改用 `IslandCapsuleDrawable`、狀態膠囊 DND/模式/充電、第二膠囊交換或展開、收合下拉與水平滑動切換候選項目、展開時背景模糊控管）。
  - **Batch 4（4-Tab UI 整併與文件同步）**：
    - 替換 `ui/pie/PieWheelEditor.kt`、`PieMenusEditor.kt`、`PieOuterRingEditor.kt` 純文字元為 `ic_corona_*` 向量圖示，並升級即時幾何預覽與模擬選取開關。
    - 重構 `ui/pie/PieTab.kt`（4 分段：把手與互動／外觀與尺寸／輪盤與選單／外圈調整環）。
    - 新增 `ui/island/IslandTab.kt`（3 分段整合 `AppearanceTab` 與 `FeaturesTab` 及新增設定）與 `ui/settings/SettingsTab.kt`（語言、診斷日誌、重置預設值、版本資訊）。
    - 更新 `ui/OverviewTab.kt`（雙主開關、風格摘要、權限檢查表）與 `MainActivity.kt`（4-Tab：總覽／動態島／輪盤／設定）。
    - 更新 `app/build.gradle.kts`（`versionCode = 9`、`versionName = "0.5.0-phase4b"`）、`docs/SPEC.md`、`docs/ARCHITECTURE.md`（正式開放 `SurfaceStyle` 並記錄策略解耦原則）。

## 驗證方式
- 執行 `.\gradlew.bat assembleDebug --no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx1024m -XX:+UseSerialGC -XX:TieredStopAtLevel=1" "-Pkotlin.compiler.execution.strategy=in-process"`（搭配 Android Studio JBR），`BUILD SUCCESSFUL in 45s`（6 executed, 30 up-to-date），exit code 0。
- 無新增編譯錯誤或警告；僅既有 `IslandActivity.kt` `@StringRes` 提示（KT-73255）、`DynamicIslandView.kt` 第 2559 行 `ViewCompat.getWindowInsetsController` deprecation 提示及 AGP 9.0/10.0 deprecation 警告。

## 下一步（實機驗證 Phase 4B）
1. 在 Galaxy A56 5G 實機驗證 Phase 3H：
   - 三星碼表自動走秒、暫停／繼續切換、Lap 不跳秒（`adb logcat -s CoronaTimer`）。
   - Quick Share 等待／傳送顯示流動進度條，完成／失敗 `3s` 自動收合，且尊重黑白名單（`adb logcat -s CoronaQuickShare`）。
   - 生物辨識掃描與解鎖綠勾（`ACTION_SCREEN_ON` / `ACTION_SCREEN_OFF` / `ACTION_USER_PRESENT` 去重與防誤觸，`adb logcat -s CoronaBiometric`）。
   - Shizuku 單一回呼授權流程與事後授權自動補觸發 Heads-up 抑制。
2. 實機驗證 Phase 4A 單手扇形選單（左右把手避讓、第一層／第二層選單環、外圈滑桿鎖定、Quick Settings 暫停圖塊）。

## 已知問題 / 待辦備忘
- Windows 開發機記憶體分頁檔偏小，若直接執行 `.\gradlew.bat assembleDebug` 發生 Kotlin daemon / Dex 記憶體不足（DOS error 1455），可加上 `--no-daemon --max-workers=1 "-Dorg.gradle.jvmargs=-Xmx768m" "-Pkotlin.compiler.execution.strategy=in-process"`。
- `EnergyRingView` 目前仍與動態島總開關（`islandEnabled`）及智慧避讓耦合。
