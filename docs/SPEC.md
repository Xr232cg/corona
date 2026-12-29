# 專案名稱：A56 Island + One-Hand Pie (功能導向整合版)

請幫我從零建立一個專為 **Samsung Galaxy A56 5G** 設計的個人側載 Android App（不上架 Google Play），整合「完整動態島」與「Sensu 風格單手扇形選單的全部實用功能」。
**設計原則**：同時整合「完整動態島」與「單手扇形選單（Pie Menu）」，並正式開放可切換的視覺風格系統 **`SurfaceStyle`**（`MINIMAL` 極簡幾何 / `FROSTED_GLASS` 毛玻璃 / `RETRO_3D` 復古立體）。風格渲染必須透過策略模式與主 View 邏輯解耦（`PieSurfaceRenderer.kt`、`IslandSurfaceDecorator.kt`），並維持 **120Hz 流暢度（`onDraw()` 零配置）、跨視窗模糊自動降級、觸控穿透精準度與低耗電穩定性**。

## 一、目標環境與技術棧
- **目標裝置**：Samsung Galaxy A56 5G（6.7 吋 1080×2340 120Hz 居中挖孔、Exynos 1580、8/12GB RAM、45W 快充、Bluetooth 5.3）
- **系統相容**：Android 15（One UI 7.0）至 Android 17（One UI 9.0）
- **語言與框架**：Kotlin、`minSdk = 26`、`targetSdk = 36`（`compileSdk = 36`）
- **UI 與繪製**：
  - 設定介面：Jetpack Compose + Material 3（簡潔功能清單為主）
  - 懸浮層（動態島 + 邊緣把手 + 扇形輪盤）：共用單一 `AccessibilityService`（`TYPE_ACCESSIBILITY_OVERLAY`），以高效能自訂 View / Canvas + SpringAnimation 繪製以維持 120Hz
- **儲存與狀態**：Kotlin Coroutines + StateFlow、`DataStore Preferences`（支援匯出／匯入 JSON 手動與 WorkManager 排程備份）

## 二、共用核心架構（避免重複搶權限）
請用清晰的 Package 分層：
- `core/`：DataStore、事件匯流排、權限檢查、共用背景狀態（目前前景 App、橫向/全螢幕、鍵盤彈出、鎖屏、排除清單）、備份與還原
- `services/`：
  - `UnifiedAccessibilityService`（同時託管動態島 View、左右邊緣觸控穿透把手與扇形輪盤 View，統一管理圖層與觸控事件）
  - `UnifiedNotificationListener`（同時供給動態島與輪盤「正在播放」模組的媒體資訊與通知事件）
  - `UnifiedMediaMonitor`（`MediaSessionManager` 封裝，支援多媒體 App 切換與 SeekBar 拖曳）
  - `SystemEventReceiver`（充電/快充、藍牙、勿擾/靜音/飛航/熱點、隱私燈）
  - `PiePauseTileService`（Quick Settings 快速暫停圖塊）
  - `ShizukuBridge`（選配，供夜燈、灰階、動畫速度、顯示觸控點等進階動作使用）
- `island/`：動態島 UI、Spring 動畫、雙膠囊分裂（Split Island）、Energy Ring、Edge Lighting、進行中活動解析器、通知直接回覆（`RemoteInput`）
- `pie/`：
  - `EdgeHandleView`（左右邊緣觸控穿透把手、鍵盤避讓自動上移）
  - `PieMenuView`（Canvas 繪製單一極簡深色/半透明輪盤、中心死區、多層嵌套圓環、最多 3 條外圈弧形滑桿、文字提示膠囊）
  - `ActionRegistry`（70+ 系統動作、捲動動作、App/捷徑、長按第二動作）
  - `LiveModulesProvider`（正在播放、行事曆、目前 App 管理）
- `ui/`：權限與 One UI 穩定性引導頁、動態島挖孔校準滑桿、圓環與動作編輯器、滑桿與把手位置設定、排除 App 清單、備份還原頁面

## 三、動態島完整功能規格（維持原方案）
1. **媒體控制**：收合顯示縮小專輯封面與波形；展開含歌名、歌手、SeekBar、上下首/播放暫停、多媒體 App 左右切換。
2. **通知與回覆**：攔截 LINE/IG/Discord/簡訊等通知，自動展開與 N 秒後收合，支援 `RemoteInput` 直接回覆、標記已讀與白/黑名單。
3. **進行中活動 & Split Island**：來電/通話秒數、計時器/碼表/鬧鐘、導航（Google Maps）、外送進度、下載進度；雙活動時分裂為「主膠囊 + 副圓球」。
4. **系統與硬體狀態**：充電/快充狀態、藍牙耳機連線與可讀取電量、麥克風/相機隱私指示點、靜音/震動/勿擾/飛航/熱點回饋。
5. **效率工具與視覺**：快捷動作列（手電筒、截圖、鎖屏、開相機、聲音模式、常用捷徑）、剪貼簿入口、Energy Ring（挖孔邊緣電量光環）、Edge Lighting、專輯封面主色變換、Spring 動畫。
6. **校準與手勢**：X/Y/寬高/圓角滑桿（搭配 `displayCutout` 初始建議）、單擊展開 / 長按開 App 或快捷選單 / 左右滑收起或切換。

## 四、單手扇形選單功能規格（Sensu 純功能版，不含主題外觀）
1. **觸發把手與智慧避讓**：
   - 左右邊緣獨立開關、大小與垂直位置調整。
   - **觸控穿透（Pass-through）**：點擊或滑動把手但未達開啟門檻時，必須將事件完整傳回底層 App，不影響正常滑動。
   - **鍵盤彈出自動上移**：偵測 IME 高度，把把手暫時移到鍵盤上方避免誤觸。
   - **自動停用**：遊戲、全螢幕影片、橫向模式、鎖定畫面與自訂排除 App 中自動隱藏。
   - 提供 Quick Settings 圖塊一鍵暫停／恢復。
2. **動作庫與快捷操作**：
   - 支援返回、首頁、多工、通知欄、快速設定、鎖屏、截圖、手電筒、自動旋轉、勿擾模式、Wi-Fi、藍牙、深色模式、媒體控制。
   - 支援螢幕捲動動作（向上翻頁、向下翻頁、捲動至頂端、捲動至底部）。
   - 支援放入任意 App 與第三方 App 捷徑（Shortcut）。
   - 支援 **長按第二動作**（在單一扇形、群組或圓環上停留觸發）。
   - 支援快速滑過（Flick past）與可調強度的觸覺回饋（Haptics）及動畫速度（超過 100% 時同步加速收合）。
3. **圓環系統（Rings）**：
   - 內建預設圓環 + 無上限自訂圓環 + **嵌套子圓環（圓環內再開圓環）** + 最近使用 App 圓環。
4. **外圈弧形滑桿（最多同時 3 條）**：
   - 螢幕亮度（`WRITE_SETTINGS`）、媒體音量、鈴聲音量、鬧鐘音量、手電筒亮度強度（Android 13 / API 33 使用 `CameraManager.turnOnTorchWithStrengthLevel`，執行時動態偵測裝置最大段數）、歌曲播放進度（SeekBar）。
5. **即時動態模組（Live Modules）**：
   - **正在播放**：共用 `UnifiedMediaMonitor` 顯示封面、播放控制與進度。
   - **行事曆**：按需請求日曆權限，顯示當天剩餘與接下來數日行程。
   - **目前 App 管理**：針對前景 App 提供「強制停止（引導開啟該 App 設定頁協助操作）」、「App 資訊」、「通知設定」、「分割畫面」。
6. **進階系統動作（選配 Shizuku / ADB）**：
   - 未安裝或未授權 Shizuku 時隱藏或標示未授權；授權後提供夜燈（Night Light）、灰階模式、系統動畫速度、顯示觸控點等 `WRITE_SECURE_SETTINGS` 動作。
7. **防誤觸重點（修正已知設計痛點）**：
   - **中心圓孔嚴格死區（Dead zone）**：圓孔邊緣絕不觸發扇形選取切換。
   - **嵌套圓環與滑桿動線隔離**：避免手指想直滑穿越扇形去拉外圈滑桿時，誤觸展開子圓環導致外圈滑桿消失（可透過停留毫秒數門檻或外滑速度判定區分）。
8. **設定管理**：
   - 支援 Android 13+ 獨立 App 語言設定。
   - 支援全部設定（動態島校準 + 輪盤圓環配置 + 排除清單）的 JSON **手動與排程自動備份／還原**。

## 五、權限引導（採按需請求策略）
設定首頁列出狀態檢查表，進階權限只在啟用對應功能時請求：
1. 無障礙服務（必要）
2. 通知存取權（動態島通知／媒體與輪盤「正在播放」用）
3. 電池最佳化設為「無限制」（防 One UI 殺後台）
4. 修改系統設定 `WRITE_SETTINGS`（亮度滑桿用）
5. 藍牙連線 / 電話狀態（硬體回饋用）
6. 行事曆讀取（僅在啟用行事曆模組時請求）
7. Shizuku / ADB（僅在啟用進階系統動作時請求）
8. 提醒至三星「設定 → 鎖定螢幕和 AOD → Now Bar」關閉媒體播放器避免狀態列膠囊重疊

## 六、分階段開發流程（每階段先確保 Gradle 編譯通過）
- **Phase 1（共用骨架與基礎懸浮）**：專案架構、DataStore、`UnifiedAccessibilityService`、權限引導頁、動態島基礎膠囊與挖孔校準滑桿。
- **Phase 2（媒體與通知核心）**：`UnifiedNotificationListener`、`UnifiedMediaMonitor`、動態島音樂控制、通知彈窗與 `RemoteInput` 直接回覆。
- **Phase 3（進行中活動與系統回饋）**：Priority Queue、Split Island、通話/計時器/導航/外送/下載解析、充電/藍牙/隱私燈/模式回饋、Energy Ring、Edge Lighting、快捷工具列與共用避讓邏輯。
- **Phase 4（單手輪盤核心）**：`EdgeHandleView`（觸控穿透、鍵盤自動上移、Quick Settings 暫停圖塊）、`PieMenuView`（極簡預設外觀、中心死區、嵌套圓環與防衝突動線）、`ActionRegistry`（系統動作、捲動動作、App/捷徑、長按第二動作）。
- **Phase 5（弧形滑桿與即時模組）**：最多 3 條弧形滑桿（亮度、音量、API 33 手電筒強度、音樂進度）、正在播放、行事曆、目前 App 管理。
- **Phase 6（進階與收尾）**：Shizuku/ADB 進階動作、手動／排程備份還原、Android 13+ 獨立語言設定、Galaxy A56 實機 120Hz 效能與邊緣手勢調校。

請先確認整體模組與觸控事件流設計（特別是動態島、觸控穿透把手與扇形輪盤如何在同一個 `AccessibilityService` 內互不干擾），再開始實作 **Phase 1**。