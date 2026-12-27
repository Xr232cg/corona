---

### 3. `docs/STATUS.md`（加上純英文註解頭）

```markdown
<!-- UTF-8 alignment header for 1024-byte chunk boundary. Adjust hyphens if needed.
PAD: ------------------------------------------------------------------------- -->

# STATUS.md — 專案進度與交接紀錄

- **目前階段**：Phase 0（尚未建立專案，準備進入 Phase 1）
- **最新穩定 Commit / Tag**：無
- **最後驗證裝置**：Samsung Galaxy A56 5G（尚未實機測試）

## 已完成項目
- [x] 確立技術選型（純 Kotlin + Compose + 自訂 Canvas）
- [x] 定案統一功能規格（`docs/SPEC.md`）與架構規範（`docs/ARCHITECTURE.md`）

## 下一步（Phase 1）
1. 建立 Gradle 專案骨架（`minSdk = 26`、`compileSdk = 36`、`targetSdk = 36`）與上述 package 結構。
2. 實作 `core/`（`DataStore`、事件匯流排、權限檢查工具）。
3. 實作 `UnifiedAccessibilityService` 基礎骨架與 3 圖層管理介面（先掛載基礎 `DynamicIslandView`）。
4. 建立設定首頁的權限引導清單與動態島挖孔校準滑桿（X/Y/寬高/圓角）。
5. 確認 `./gradlew assembleDebug` 編譯通過。

## 已知問題 / 待辦備忘
- 無