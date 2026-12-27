<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# AGENTS.md — 開發規則與紅線

本文件為所有 AI Agent 的最高指導原則。開始任何修改前，請先閱讀本檔、`docs/SPEC.md`、`docs/ARCHITECTURE.md` 與 `docs/STATUS.md`。

## 專案定位
- **目標裝置**：Samsung Galaxy A56 5G（6.7 吋 1080×2340、120Hz、居中挖孔、Android 15 / One UI 7.0 至 Android 17 / One UI 9.0）
- **產品性質**：個人側載 APK（不上架 Google Play），整合「完整動態島」與「Sensu 風格單手扇形選單純功能版」

## 技術紅線（禁止違反）
1. **純 Kotlin 原生開發**：禁止引入 Rust/NDK、Flutter、React Native 等額外語言或跨平台引擎。
2. **SDK 版本**：`minSdk = 26`、`compileSdk = 36`、`targetSdk = 36`。
3. **單一核心服務**：所有懸浮視圖（動態島、左右邊緣把手、扇形輪盤）**必須**掛載在同一個 `UnifiedAccessibilityService`（`TYPE_ACCESSIBILITY_OVERLAY`），禁止新增第二個 `AccessibilityService` 或重複註冊通知監聽服務。
4. **UI 與繪製分工**：
   - 設定頁、編輯器、引導頁使用 **Jetpack Compose + Material 3**。
   - 懸浮層使用 **自訂 View / Canvas + SpringAnimation** 維持 120Hz 流暢度；禁止在拖曳/滑動熱路徑中執行耗時計算或配置大量物件。
5. **不做外觀裝飾**：單手扇形選單**不實作** Sensu 的 6 大外觀主題（Expressive / Glass / Retro / Monolith / Noir / Dot）、8 種把手形狀、複雜色盤或音效集，維持極簡高對比預設介面。
6. **權限按需請求**：行事曆、Shizuku、`WRITE_SETTINGS` 等進階權限僅在使用者啟用對應功能時引導授權，不可在首次啟動時強制一次要求。
7. **防呆相容**：動畫邏輯必須處理系統關閉動畫（`animator_duration_scale == 0`）的情況，避免狀態卡死。

## 分工與檔案修改原則
- 每個任務只修改指定範圍的 package（例如 `island/` 或 `pie/`）。
- 若需修改共用檔案（`build.gradle.kts`、`AndroidManifest.xml`、`core/`、`services/UnifiedAccessibilityService.kt`），請先明確列出變更內容與原因，保持介面最小改動。

## 完成標準（必做）
1. 執行 `./gradlew assembleDebug` 並確認編譯通過、無阻斷錯誤。
2. 更新 `docs/STATUS.md`，記錄本次新增/修改的檔案、驗證方式、已知問題與下一階段建議。