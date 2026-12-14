# Spec Delta

## Purpose

規範智慧停車場管理系統前端儀表板之深色中控台視覺風格、1920x1080 Bento Grid 版面配置、緊湊型車位看板、下拉選單完整顯示及獨立錯誤提示保留行為。

## ADDED Requirements

### Requirement: SaaS dark control-center visual system
系統前端頁面 MUST 採用深色智慧中控台視覺風格，具備層次化深色底板、細緻半透明邊框、等寬與對齊數字字體（`tabular-nums`），以及輸入聚焦光暈與按鈕微互動轉場。

#### Scenario: Dashboard renders with dark control-center styling
- **WHEN** 使用者於瀏覽器開啟停車場管理首頁
- **THEN** 頁面以深色中控台配色、層次化卡片邊框與對齊數字呈現，且保留各區塊既有的狀態徽章與結構化明細表格

### Requirement: Bento Grid layout for 1920x1080 FHD viewport
系統前端頁面在 1920x1080 (FHD) 解析度下 MUST 採用 Bento Grid 排版架構，讓「1. 車位管理看板」每排緊湊顯示 8 至 12 個車位格，並將「6. 營收與使用率報表」跨欄展開顯示 KPI 指標與明細。

#### Scenario: Compact spot grid and full-width report on 1920x1080
- **WHEN** 視窗寬度為 1920px（FHD）時檢視儀表板
- **THEN** 車位管理看板每排緊湊排列 8 至 12 個車位格，且報表區塊跨欄呈現頂部 KPI 數字卡與並列明細表

### Requirement: Unclipped dropdown labels and non-destructive error banner
系統前端表單之 `<select>` 下拉選單文字在 1920x1080 解析度下 MUST 完整顯示不被裁切；且 2、3、4 號區塊發生錯誤時 MUST 顯示於獨立提示橫幅，不得覆蓋既有試算金額或明細卡片。

#### Scenario: Select options remain readable without truncation
- **WHEN** 使用者檢視或展開入場車種、身障優惠或支付方式下拉選單
- **THEN** 所有選項文字皆完整顯示且無水平裁切

#### Scenario: Error preserves existing quote card
- **WHEN** 使用者先完成費用試算，隨後輸入不足額金額執行結帳導致錯誤
- **THEN** 錯誤訊息顯示於獨立提示橫幅，原有的試算金額卡片維持保留不被覆蓋

### Requirement: Backend Java logic remains unchanged
本次視覺升級 MUST 僅調整前端靜態資源（HTML/CSS），不得修改任何後端 Java 服務、模型或 API 端點行為。

#### Scenario: Existing API contracts preserved
- **WHEN** 前端透過既有 `/api/*` 端點執行入場、試算、繳費、離場、遺失補登與報表查詢
- **THEN** 所有請求參數與回應結構維持與改版前完全一致
