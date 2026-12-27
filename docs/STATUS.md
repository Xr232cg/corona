<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目前版本**：`0.3.2-phase3b`
- **目前階段**：Phase 3B（計時器時間顯示修復、Energy Ring、Edge Lighting 與版本號同步已完成並通過 `assembleDebug`）
- **最後驗證裝置**：Samsung Galaxy A56 5G（待實機驗證 Phase 3B）

## 已完成項目
- [x] Phase 1–3A.1 核心功能（動態島、媒體控制、通知與 `RemoteInput`、進行中活動解析、Priority Queue、Split Island、硬體回饋、`SpringAnimation`、智慧避讓、前相機孔安全區、模糊封面、中英雙語即時切換）。
- [x] **Task A：修復計時器時間不顯示**（`island/ActivityParser.kt`）：
  - `parseFromRemoteViews()` 移除 `textStr != "00:00"` 誤殺條件，只要 `baseElapsed > 0L && (!countDown || epochMs > now)` 即可採用（`"00:00"` 時僅將 `displayTimeText` 留空）。
  - 補齊 `CoronaTimer` 診斷 Log（印出 `chronos.size`、`texts`、每個 `Chronometer` 的 `base`/`elapsedNow`/`countDown`/`diffMs`/`text` 與 `onFailure` 警告）。
- [x] **Task B：實作 Energy Ring**（`island/EnergyRingView.kt`）：
  - 自訂 `View` + `Canvas` 繪製挖孔周圍電量圓環（底軌 `#33FFFFFF`、`Cap.ROUND`），依快充／充電／低電量（`<= 15%` / `<= 30%`）／一般電量自動變色。
  - `services/SystemEventReceiver.kt` 於 `initInitialStates()` 與 `ACTION_BATTERY_CHANGED` 同步發布 `BatteryState`。
  - `services/UnifiedAccessibilityService.kt` 掛載不可觸控圖層並對齊挖孔座標與尺寸，支援開關與全螢幕／橫向避讓。
- [x] **Task C：實作 Edge Lighting**（`island/EdgeLightingView.kt`）：
  - 全螢幕不可觸控覆蓋層，貼合 `42dp` 螢幕圓角，使用 `SweepGradient` 旋轉動畫繪製邊緣流光；平時維持 `View.GONE`，僅於通知／硬體提示或設定頁測試時顯示，結束自動切回 `GONE`，相容 `animator_duration_scale == 0`。
- [x] **設定儲存、雙語 UI 與版本號同步**：
  - `core/bus/CoronaEventBus.kt` 新增 `BatteryState`、`EdgeLightEvent` 及對應 `StateFlow` 與控制方法。
  - `core/data/IslandConfigStore.kt` 新增 `energyRingEnabled`、`energyRingThicknessDp`、`edgeLightingEnabled`、`edgeLightingDurationMs`。
  - `ui/AppearanceTab.kt`、`res/values/strings.xml`、`res/values-zh-rTW/strings.xml` 新增 Energy Ring 與 Edge Lighting 設定卡片及「測試邊緣流光」按鈕。
  - `app/build.gradle.kts` 將 `versionName` 同步更新為 `"0.3.2-phase3b"`。

## 驗證方式
- 執行 `.\gradlew.bat assembleDebug`（搭配 Android Studio JBR）編譯通過，`BUILD SUCCESSFUL`。

## 下一步（實機驗證與進入 Phase 4）
1. 在 Galaxy A56 5G 實機驗證：
   - 三星時鐘計時器倒數顯示（若仍異常請擷取 `adb logcat -s CoronaTimer` 確認實際通知欄位）。
   - Energy Ring 挖孔對齊、粗細調整與充電變色；Edge Lighting 測試流光與通知觸發。
2. 進入 **Phase 4**：單手扇形選單核心（`EdgeHandleView` 觸控穿透與鍵盤上移、`PieMenuView` 中心死區與嵌套圓環、`ActionRegistry`、`PiePauseTileService`）。

## 已知問題 / 待辦備忘
- 產生專案文字快照（`digest.txt`）時，部分 UTF-8 檔案因 Windows 預設 `cp950` 編碼出現讀取錯誤；後續讀取或打包請統一指定 UTF-8。
