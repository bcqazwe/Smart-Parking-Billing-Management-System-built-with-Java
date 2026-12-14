# Design

## Context

`src/main/resources/static/index.html` 目前由 `ParkingWebServer` 提供服務，已具備 6 大功能區塊、結構化明細卡片、`details.raw-json` 原始 JSON 檢視與 2/3/4 號區塊獨立錯誤橫幅（`.alert-banner`）。本設計針對該單頁檔案進行 CSS 視覺升級與 Bento Grid 排版重構（動機見 `proposal.md`）。

## Goals / Non-Goals

**Goals:**
- 套用 Linear／Vercel 風格深色中控台設計語言（分層表面色、細邊框、微漸層背景、焦點光暈、按鈕 hover 微動畫）。
- 在 1920x1080 (FHD) 視窗下建立清晰的 12 欄 Bento Grid 版面：
  - 頂部置入精簡系統標頭列（顯示系統名稱與整體使用率摘要，或保持既有標頭並強化視覺）。
  - 「1. 車位管理看板」跨全欄或寬欄，內部 `.spot-grid` 改為每排 8–12 個緊湊車位格（含左側狀態色條與緊湊內距）。
  - 「2. 車輛入場」、「3. 計費／優惠／繳費離場」、「4. 遺失票券與黑名單」、「5. 票券即時清單」依操作頻率與欄位寬度分配欄寬，確保所有 `<select>` 下拉選單有足夠空間不裁切文字。
  - 「6. 營收與使用率報表」跨全欄展開，KPI 數字卡與三組明細面板並排。
- 完整保留所有既有元素 `id`、JS 函式與 `.alert-banner` 非破壞性錯誤提示機制。

**Non-Goals:**
- 不引入外部 CSS 框架（如 Tailwind CDN）或建置工具（Vite/Webpack），維持純原生 CSS 零外部依賴，確保離線本機執行穩定。
- 不修改 `ParkingWebServer.java` 或任何 `com.parking.*` 後端 Java 類別。

## Decisions

1. **12 欄 CSS Grid Bento 佈局搭配響應式斷點**
   - 在 `@media (min-width: 1280px)`（涵蓋 1920x1080 FHD）啟用 12 欄 Bento Grid：
     - 卡片 1（車位看板）：`grid-column: span 12`，內部 `.spot-grid` 使用 `grid-template-columns: repeat(auto-fill, minmax(110px, 1fr))`（在 1920px 扣除頁面 padding 後可穩定排入 10–12 個車位格）。
     - 卡片 2（入場）：`span 4`；卡片 3（計費繳費）：`span 5`（或 `span 4` / `span 4` / `span 4` 視欄位密度調整，確保 `.row` 內兩個 `<select>` 皆有充裕寬度）；卡片 5（票券清單）：可捲動固定高度表格避免撐高整頁。
     - 卡片 6（報表）：`grid-column: span 12`，內部分為上方 3 張 KPI 卡與下方 3 欄並列明細面板。
   - 在窄螢幕（`< 1280px`）自動降級為 1–2 欄堆疊，維持可用性。

2. **下拉選單防裁切策略**
   - 移除或放寬 `.row` 內欄位的過窄壓縮：為 `<select>` 設定 `min-width: 0` 與足夠的欄位比例，必要時針對含有較長文字（如 `電動車 (ELECTRIC_CAR)`、`電子支付 (ELECTRONIC)`）的表單列調整 `flex` 比例或改用 `grid-template-columns: repeat(auto-fit, minmax(150px, 1fr))`，確保在 1920x1080 下文字 100% 完整顯示。

3. **深色中控台微互動與無障礙細節**
   - 使用 CSS 變數統一管理表面色（`--bg`、`--surface-1`、`--surface-2`）、邊框（`rgba(148, 163, 184, 0.14)`）與狀態色。
   - 為 `.card`、`.spot`、`button` 加入 `transition: transform 0.15s ease, border-color 0.15s ease, box-shadow 0.15s ease`，並為 `.alert-banner.visible` 保留淡入微動畫。

## Risks / Trade-offs

- **純 CSS 調整依賴既有卡片順序** → 在 `index.html` 為 6 張卡片加上語意化 class（如 `card-spots`、`card-entry`、`card-payment`、`card-exception`、`card-tickets`、`card-report`），比 `:nth-child()` 更穩固且不影響任何 JS 邏輯或 `id`。
