<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# ARCHITECTURE.md — 專案架構與共享契約

## 一、Package 分層
```text
app/src/main/java/com/xr232cg/corona/
├── MainActivity.kt                     # 入口 Activity（設定頁、權限引導與挖孔校準介面）
├── core/
│   ├── data/
│   │   └── IslandConfigStore.kt        # DataStore Preferences（目前含動態島尺寸/座標）、JSON 備份/還原
│   ├── i18n/
│   │   └── CoronaLocale.kt             # 多語系動態切換（跟隨系統 / 繁體中文 / English）
│   ├── bus/                            # 共用事件匯流排與 StateFlow（媒體、通知、前景 App、系統狀態）
│   ├── permissions/                    # 權限與 One UI 電池最佳化狀態檢查工具
│   └── model/                          # IslandActivity、PieRing、PieAction、ExclusionConfig 等核心模型
├── services/
│   ├── UnifiedAccessibilityService.kt  # 唯一無障礙服務，統一管理 3 個懸浮圖層與觸控調度
│   ├── UnifiedNotificationListener.kt  # 唯一通知監聽服務，同時供給動態島與輪盤「正在播放」
│   ├── UnifiedMediaMonitor.kt          # MediaSessionManager 封裝（多 App 切換、SeekBar）
│   ├── SystemEventReceiver.kt          # 充電/快充、藍牙、勿擾/靜音/飛航/熱點、隱私燈、解鎖成功事件
│   ├── OutputSwitcherActivity.kt       # 透明無轉場 Activity，供系統 MediaRouter2 輸出切換器使用
│   ├── PiePauseTileService.kt          # Quick Settings 一鍵暫停/恢復輪盤圖塊
│   └── ShizukuBridge.kt                # 選配 Shizuku / ADB（WRITE_SECURE_SETTINGS）橋接
├── island/                             # 動態島專屬模組（Agent A 範圍）
│   ├── DynamicIslandView.kt            # 膠囊與展開視圖、Spring 動畫、雙膠囊分裂（Split Island）
│   ├── MiniMediaStatusView.kt          # 收合膠囊右側動態媒體狀態圖示（波形／緩衝／暫停）
│   ├── MediaWaveSeekBar.kt             # 可拖曳動態波形／發光圓條媒體進度條（120Hz 零配置）
│   ├── IslandEffectViews.kt            # 解鎖掃描／打勾動畫、語音助理波形、錄音紅點脈動
│   ├── ActivityParser.kt               # 通話、錄音、計時器/鬧鐘、導航、外送、下載解析
│   ├── ReplyHandler.kt                 # Notification RemoteInput 直接回覆與標記已讀
│   ├── EnergyRingView.kt               # 挖孔邊緣電量環
│   └── EdgeLightingView.kt             # 全螢幕邊緣流光覆蓋層
├── pie/                                # 單手扇形選單專屬模組（Agent B 範圍）
│   ├── EdgeHandleView.kt               # 左右邊緣觸控穿透把手、IME 鍵盤避讓上移
│   ├── PieMenuView.kt                  # Canvas 輪盤、中心死區、嵌套圓環、最多 3 條弧形滑桿
│   ├── ActionRegistry.kt               # 70+ 系統/捲動動作、App/捷徑、長按第二動作
│   └── LiveModulesProvider.kt          # 正在播放、行事曆、目前 App 管理
└── ui/                                 # Jetpack Compose 設定介面與引導頁
    ├── onboarding/                     # 權限清單、Now Bar 關閉提醒、電池「無限制」引導
    ├── island/                         # 挖孔 X/Y/寬高/圓角校準滑桿、白/黑名單、外觀特效開關
    ├── pie/                            # 把手位置/大小、圓環與動作編輯器、滑桿配置
    └── settings/                       # 排除 App、備份/還原、Android 13+ 獨立語言設定