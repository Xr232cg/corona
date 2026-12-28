<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **專案名稱 / 套件**：Corona Island（`com.xr232cg.corona`）
- **目前版本**：`0.3.3-phase3c`
- **目前階段**：Phase 3B.1 收尾與 Phase 3C（島內快捷工具列與剪貼簿入口）已完成並通過 `assembleDebug`
- **最後驗證裝置**：Samsung Galaxy A56 5G（待實機驗證 Phase 3B.1 / 3C）

## 已完成項目
- [x] Phase 1–3B 核心功能（動態島、媒體控制、通知與 `RemoteInput`、進行中活動解析、Priority Queue、Split Island、硬體回饋、`SpringAnimation`、智慧避讓、前相機孔安全區、模糊封面、中英雙語即時切換、Energy Ring、Edge Lighting）。
- [x] **Phase 3B.1 收尾修復**：
  - `island/ActivityParser.kt`：`parseFromRemoteViews()` 依序遍歷 `bigContentView`、`contentView`、`headsUpContentView`；加入 `abs(when - postTime) < 2000L` 判斷；`TIME_REGEX` 回退加入鬧鐘／時刻防誤判保護；擴充 `CoronaTimer` 診斷 Log（含 `postTime`、`elapsed`、`category`、`flags`、`hasHeadsUpCV` 與非 Bitmap `extras`）。
  - `island/DynamicIslandView.kt`：
    - `openSystemAudioOutputPanel()` 優先透過 `ShizukuBridge.isShizukuPermissionGranted()` 呼叫 `launchMediaOutputViaShizuku(pkg)`，未授權或失敗時退回音量面板／音量條。
    - `chronometerRunnable` 倒數歸零時顯示 `"00:00"` 並停止 `postDelayed`。
    - `buildCollapsedMediaRow()` 與 `buildCollapsedActivityRow()` 改為左右等寬對稱兩翼（`weight = 1f`），維持 `cutoutGapView` 居中對齊。
    - `autoDismissRunnable`、`markReadBtn`、`submitReply()` 統一透過 `dismissActiveNotificationPanel()` 收合。
  - `island/EdgeLightingView.kt`：API 31+ 讀取 `rootWindowInsets?.getRoundedCorner(POSITION_TOP_LEFT)?.radius`（無值退回 `42dp`），並為流光動畫加入頭尾 alpha 淡入淡出。
  - `services/UnifiedAccessibilityService.kt`：動態島處於展開卡片／通知／系統提示／快捷工具列時暫時隱藏 `EnergyRingView`，避免浮在膠囊內容上方。
- [x] **Phase 3C 實作（島內快捷工具列與剪貼簿入口）**：
  - 新增 `island/IslandQuickActions.kt`：支援手電筒（`CameraManager.setTorchMode`）、截圖（`GLOBAL_ACTION_TAKE_SCREENSHOT`）、鎖屏（`GLOBAL_ACTION_LOCK_SCREEN`）、開相機、聲音模式循環（響鈴／震動／靜音，靜音前檢查 `isNotificationPolicyAccessGranted` 並引導授權），以及短暫取焦讀取剪貼簿預覽／重新複製。
  - `AndroidManifest.xml` 加入 `ACCESS_NOTIFICATION_POLICY`。
  - `core/data/IslandConfigStore.kt`、`ui/FeaturesTab.kt`、`values/strings.xml`、`values-zh-rTW/strings.xml` 新增 `quickActionsEnabled` 開關與雙語文案。
  - `island/DynamicIslandView.kt` 新增 `DisplayMode.QUICK_ACTIONS`（長按收合／待機膠囊開啟）。
  - `app/build.gradle.kts` 更新為 `versionCode = 2`、`versionName = "0.3.3-phase3c"`。
  - `docs/ARCHITECTURE.md` 補列 `CoronaLocale.kt`、`MiniMediaStatusView.kt`、`EdgeLightingView.kt`、`IslandQuickActions.kt`。

## 驗證方式
- 執行 `.\gradlew.bat assembleDebug`（搭配 Android Studio JBR）編譯通過，`BUILD SUCCESSFUL`。

## 下一步（實機驗證與進入 Phase 4）
1. 在 Galaxy A56 5G 實機驗證：
   - 三星時鐘計時器與 `CoronaTimer` Logcat。
   - 長按動態島開啟快捷工具列（手電筒、截圖、鎖屏、相機、聲音模式切換與剪貼簿讀取／複製）。
   - Energy Ring 於展開態自動隱藏、收合／待機態正常顯示。
2. 進入 **Phase 4**：單手扇形選單核心（`EdgeHandleView` 觸控穿透與鍵盤上移、`PieMenuView` 中心死區與嵌套圓環、`ActionRegistry`、`PiePauseTileService`）。

## 已知問題 / 待辦備忘
- `EnergyRingView` 目前仍與動態島總開關（`islandEnabled`）及智慧避讓耦合（總開關關閉或橫向／全螢幕避讓時一併隱藏）。
- 產生專案文字快照（`digest.txt`）時，部分 UTF-8 檔案因 Windows 預設 `cp950` 編碼出現讀取錯誤；後續讀取或打包請統一指定 UTF-8。
