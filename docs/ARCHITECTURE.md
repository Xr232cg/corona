# STRUCTURE.md — Corona Island 專案結構與架構總覽

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目標環境**：Samsung Galaxy A56 5G（6.7 吋 1080×2340、120Hz、居中挖孔、Android 15 / One UI 7.0 至 Android 17 / One UI 9.0）
- **版本基準**：`0.5.0-phase4b`（`versionCode = 9`；已完成 `SurfaceStyle` 三風格架構、Pie 幾何／渲染重構、統一圓角幾何圖示、4-Tab UI 整併、動態島下拉與狀態膠囊／勿擾連動）
- **技術棧**：純 Kotlin 原生、`minSdk = 26`、`compileSdk = 36`、`targetSdk = 36`、Jetpack Compose + Material 3（設定介面）、自訂 View / Canvas + SpringAnimation（懸浮圖層）

---

## 一、核心紅線與原則

1. **單一無障礙服務**：所有懸浮圖層（動態島、挖孔電量環、邊緣流光、左右邊緣把手、扇形輪盤）皆掛載於同一個 `UnifiedAccessibilityService`（`TYPE_ACCESSIBILITY_OVERLAY`），禁止新增第二個 `AccessibilityService` 或重複註冊通知監聽服務。
2. **120Hz 繪製效能**：懸浮層 `onDraw()` 與拖曳熱路徑嚴禁配置新物件或執行阻塞 IPC；設定值與動畫倍率（`animator_duration_scale`）須快取，並處理關閉系統動畫（`= 0`）的情況避免狀態卡死。
3. **可切換視覺風格與解耦**：開放 `SurfaceStyle`（`MINIMAL` / `FROSTED_GLASS` / `RETRO_3D`），並透過 `pie/PieSurfaceRenderer.kt` 與 `island/IslandSurfaceDecorator.kt` 以策略模式抽離渲染邏輯；跨視窗模糊須先檢查 API 31+ `WindowManager.isCrossWindowBlurEnabled` 並於收合／隱藏時立即清除。
4. **按需請求權限**：`WRITE_SETTINGS`、`READ_CALENDAR`、Shizuku（`WRITE_SECURE_SETTINGS`）僅在使用者啟用對應功能時引導授權。
5. **模組解耦**：`island/` 與 `pie/` 僅訂閱 `core/bus/CoronaEventBus` 的 `StateFlow`，彼此不直接引用。

---

## 二、目錄與檔案結構

> 標記說明：無標記＝`0.3.7-phase3g` 現有檔案｜`[規劃]`＝Phase 4 起待新增或重構檔案

```text
corona/
├── AGENTS.md                                # AI Agent 開發規則與紅線
├── README.md                                # 專案簡介
├── build.gradle.kts                         # 根層 Gradle 設定
├── settings.gradle.kts
├── gradle.properties                        # UTF-8、AndroidX、nonTransitiveRClass
├── docs/
│   ├── SPEC.md                              # 原始產品規格
│   ├── ARCHITECTURE.md                      # 模組契約與事件流設計
│   ├── STRUCTURE.md                         # 本文件：完整目錄結構與模組職責
│   └── STATUS.md                            # 進度紀錄與交接日誌
└── app/
    ├── build.gradle.kts                     # SDK 26/36、Compose BOM、DataStore、DynamicAnimation（[規劃] WorkManager）
    └── src/main/
        ├── AndroidManifest.xml              # 宣告主 Activity、OutputSwitcherActivity、唯一無障礙與通知服務、PiePauseTileService、WRITE_SETTINGS（[規劃] READ_CALENDAR）
        ├── res/
        │   ├── xml/
        │   │   └── accessibility_service_config.xml  # 啟用 flagRetrieveInteractiveWindows 等設定
        │   ├── values/strings.xml           # 英文文案
        │   └── values-zh-rTW/strings.xml    # 繁體中文文案
        └── java/com/xr232cg/corona/
            ├── MainActivity.kt              # 入口 Activity、Compose 導航框架與權限／Shizuku 狀態同步
            │
            ├── core/                        # 跨模組共用層
            │   ├── bus/
            │   │   └── CoronaEventBus.kt    # 統一 StateFlow 匯流排（媒體、通知、活動、Toast、BatteryState、EdgeLightEvent、UnlockAnimState、橫向/全螢幕；[規劃] 前景 App、IME 高度、鎖屏狀態）
            │   ├── data/
            │   │   ├── IslandConfigStore.kt # DataStore Preferences（corona_settings）：動態島、外觀、手勢、通知過濾、媒體輸出等所有設定
            │   │   ├── PieConfigStore.kt    # 獨立 DataStore（corona_pie_settings）：以 JSON 保存 PieConfig 三模組設定
            │   │   └── BackupManager.kt     # [規劃] 全部設定 JSON 匯出／匯入與 WorkManager 排程備份
            │   ├── i18n/
            │   │   └── CoronaLocale.kt      # 免重啟中英雙語／跟隨系統即時切換
            │   ├── model/
            │   │   ├── IslandActivity.kt    # ActivityType（含 CALL/TIMER/NAV/DOWNLOAD/RECORDING 等）、SystemEventToast、IslandAction
            │   │   ├── PieModels.kt         # PieConfig（global / rightWheelSlots / leftWheelSlots / menus / outerSliders）、PieSlotItem、PieSubMenu、OuterSliderItem
            │   │   ├── SurfaceStyle.kt      # SurfaceStyle 列舉與 SurfaceStyleCompat（跨視窗模糊偵測與光影色票計算）
            │   │   └── ExclusionConfig.kt   # [規劃] 前景排除 App 清單與避讓條件模型
            │   ├── util/
            │   │   └── CoronaHaptics.kt     # 統一觸覺回饋封裝（API 31+ VibratorManager / API 33+ USAGE_TOUCH）
            │   └── permissions/
            │       └── PermissionChecker.kt # [規劃] 自 MainActivity 抽離：無障礙、通知、電池無限制、藍牙、WRITE_SETTINGS、READ_CALENDAR 檢查
            │
            ├── services/                    # 系統服務與事件來源層
            │   ├── UnifiedAccessibilityService.kt  # 唯一無障礙服務：管理全部懸浮視圖生命週期、DisplayCutout、全螢幕／生物辨識／錄音監聽（[規劃] IME 避讓、前景 App、輪盤把手掛載）
            │   ├── UnifiedNotificationListener.kt  # 唯一通知監聽服務：黑白名單過濾、活動解析、截圖放行、Reply/Action 擷取、連結 MediaMonitor
            │   ├── UnifiedMediaMonitor.kt          # MediaSessionManager 封裝：多媒體 App 切換、封面載入、進度與緩衝追蹤
            │   ├── SystemEventReceiver.kt          # 充電／快充、藍牙電量、響鈴模式、勿擾、飛航、解鎖與亮熄屏廣播監聽（[規劃] 熱點、隱私指示）
            │   ├── OutputSwitcherActivity.kt       # 透明中繼 Activity：API 34+ MediaRouter2.showSystemOutputSwitcher() 無 Shizuku 路徑
            │   ├── ShizukuBridge.kt                # Shizuku 狀態流、Binder 監聽、WRITE_SECURE_SETTINGS 回測驗證、Heads-up 抑制（[規劃] 夜燈/灰階/動畫速度等進階動作）
            │   └── PiePauseTileService.kt          # Quick Settings 一鍵暫停／恢復單手扇形選單圖塊
            │
            ├── island/                      # 動態島專屬模組
            │   ├── DynamicIslandView.kt     # 膠囊主視圖、Spring 動畫、Split Island、媒體模糊背景、通知卡片與手勢、回覆輸入、精簡事件列
            │   ├── ActivityParser.kt        # 通話／VoIP、計時器／碼表（RemoteViews 深層解析）、導航、外送、下載、Quick Share、錄音解析
            │   ├── ReplyHandler.kt          # Notification RemoteInput 直接回覆與標記已讀
            │   ├── MiniMediaStatusView.kt   # 收合膠囊右側動態播放波形／緩衝圓點／暫停雙豎條（Canvas）
            │   ├── MediaWaveSeekBar.kt      # 可拖曳 WAVE / PILL 雙風格媒體進度條與發光進度點（Canvas）
            │   ├── EnergyRingView.kt        # 挖孔邊緣電量光環（Canvas，不可觸控）
            │   ├── EdgeLightingView.kt      # 全螢幕邊緣通知流光（Canvas，API 31+ 圓角讀取，不可觸控）
            │   ├── IslandEffectViews.kt     # UnlockAnimView（掃描/解鎖打勾）、AssistantWaveformView（聆聽/回覆波形）、RecordingDotView（錄音脈動點）
            │   └── IslandSurfaceDecorator.kt # IslandCapsuleDrawable 與按鈕材質／Retro 3D 按壓下沉回饋策略
            │
            ├── pie/                         # 單手扇形選單專屬模組（Phase 4A / 4B）
            │   ├── EdgeHandleView.kt        # 左右邊緣觸控穿透把手、防返回手勢衝突、獨立視覺厚度、連續拖曳交接
            │   ├── PieGeometry.kt           # PieLayoutMetrics 統一半徑計算與 buildRoundedSectorPath() 四角圓角扇形路徑
            │   ├── PieSurfaceRenderer.kt    # 三風格策略渲染器（Minimal / FrostedGlass / Retro3D），onDraw() 零配置
            │   ├── PieMenuView.kt           # 雙狀態同心扇形輪盤（Canvas）、中心死區、弱化/隱藏第一層切換、Dwell-to-Open 防誤觸、多條外圈弧形滑桿與 Slider Lock
            │   ├── ActionRegistry.kt        # 核心系統/媒體動作（統一 vector drawable iconRes）與 OuterSliderController 讀寫器
            │   └── LiveModulesProvider.kt   # [規劃] 正在播放、行事曆（READ_CALENDAR）、目前 App 管理
            │
            └── ui/                          # Jetpack Compose 設定與編輯介面（4-Tab：總覽 / 動態島 / 輪盤 / 設定）
                ├── Components.kt            # 共用卡片、分段控制、滑桿、色票、三風格預覽選擇器、開關元件
                ├── OverviewTab.kt           # 總覽：動態島與輪盤主開關、目前風格摘要、權限狀態檢查表
                ├── AppearanceTab.kt         # 挖孔校準、能量環、邊緣流光、色票／微光／波形／特效開關（嵌入 IslandTab）
                ├── FeaturesTab.kt           # 媒體、輸出模式、通知黑白名單與手勢、智慧避讓、Shizuku（嵌入 IslandTab）
                ├── island/
                │   └── IslandTab.kt         # 動態島 3 分段分頁（外觀與風格 / 活動與狀態 / 通知與回覆）
                ├── pie/                     # 單手輪盤編輯器（PieTab 4 分段、PieWheelEditor 即時幾何預覽、PieMenusEditor、PieOuterRingEditor）
                └── settings/
                    └── SettingsTab.kt       # 語言切換、診斷日誌開關、重置預設值、版本資訊