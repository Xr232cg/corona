<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# AGENTS.md — 開發規則與紅線

本文件為所有 AI Agent 的最高指導原則。開始任何修改前，請先閱讀本檔、`docs/SPEC.md`、`docs/ARCHITECTURE.md` 與 `docs/STATUS.md`。

## 專案定位
- **目標裝置**：Samsung Galaxy A56 5G（6.7 吋 1080×2340、120Hz、居中挖孔、Android 15 / One UI 7.0 至 Android 17 / One UI 9.0）
- **產品性質**：個人側載 APK（不上架 Google Play），整合「完整動態島」與「單手扇形選單（Pie Menu）」，支援可切換的視覺風格與材質系統。

## 技術紅線（禁止違反）
1. **純 Kotlin 原生開發**：禁止引入 Rust/NDK、Flutter、React Native 等額外語言或跨平台引擎。
2. **SDK 版本**：`minSdk = 26`、`compileSdk = 36`、`targetSdk = 36`。
3. **單一核心服務**：所有懸浮視圖（動態島、左右邊緣把手、扇形輪盤）**必須**掛載在同一個 `UnifiedAccessibilityService`（`TYPE_ACCESSIBILITY_OVERLAY`），禁止新增第二個 `AccessibilityService` 或重複註冊通知監聽服務。
4. **UI 與繪製分工**：
   - 設定頁、編輯器、引導頁使用 **Jetpack Compose + Material 3**。
   - 懸浮層使用 **自訂 View / Canvas + SpringAnimation** 維持 120Hz 流暢度；所有自訂 `View.onDraw()` 與拖曳/滑動熱路徑**嚴禁配置新物件**（`Paint` / `Path` / `RectF` / `Shader` / `Drawable` 皆須預建快取，僅於尺寸、風格或設定變更時重建）。
5. **外觀風格與效能邊界**：
   - **開放實作**可切換的視覺風格（如極簡幾何 `MINIMAL`、毛玻璃 `FROSTED_GLASS`、復古立體 `RETRO_3D`）、配色與透明度自訂，並可套用於動態島與 Pie 輪盤。
   - **跨視窗模糊降級**：毛玻璃使用 `FLAG_BLUR_BEHIND` 前須檢查 API 31+ `WindowManager.isCrossWindowBlurEnabled`；不支援或省電模式關閉時，自動降級為高質感半透明底色＋高光折射邊框，且模糊僅於需要時啟用（結束/隱藏立即清除）。
   - 未明確要求時，仍不主動引入音效包或多套額外把手形狀，避免無謂膨脹。
6. **權限按需請求**：行事曆、Shizuku、`WRITE_SETTINGS` 等進階權限僅在使用者啟用對應功能時引導授權，不可在首次啟動時強制一次要求。
7. **防呆相容**：所有動畫與按壓特效必須處理系統關閉動畫（`animator_duration_scale == 0`）的情況，避免狀態卡死。

## 分工與檔案修改原則
- 每個任務只修改指定範圍的 package（例如 `island/` 或 `pie/`）。
- **渲染與邏輯解耦**：禁止將大量風格分支塞進 `DynamicIslandView.kt` 與 `PieMenuView.kt`；外觀風格必須以策略模式抽離至獨立渲染/裝飾器檔案（如 `PieSurfaceRenderer.kt`、`IslandSurfaceDecorator.kt`）。
- 若需修改共用檔案（`build.gradle.kts`、`AndroidManifest.xml`、`core/`、`services/UnifiedAccessibilityService.kt`），請先明確列出變更內容與原因，保持介面最小改動。

## 完成標準（必做）
1. 執行 `./gradlew assembleDebug`（Windows PowerShell 使用 `.\gradlew.bat assembleDebug`）並確認編譯通過、無阻斷錯誤。
2. 更新 `docs/STATUS.md`，記錄本次新增/修改的檔案、驗證方式、已知問題與下一階段建議。