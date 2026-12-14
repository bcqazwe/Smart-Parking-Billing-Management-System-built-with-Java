# Proposal

## Why

目前 `src/main/resources/static/index.html` 雖已具備 6 個區塊的結構化明細卡片與獨立錯誤橫幅，但整體版面仍採用均等權重的自動網格，視覺層級與操作焦點不夠鮮明。為提升專案展示與日常營運操作質感，需導入 Linear／Vercel 風格的深色智慧中控台視覺系統與 Bento Grid 排版架構，同時確保在 1920x1080 (FHD) 解析度下所有下拉選單與車位看板皆能完整清晰呈現。

## What Changes

- 將 `src/main/resources/static/index.html` 的 CSS 視覺系統升級為 Linear／Vercel 風格深色智慧中控台（極細半透明邊框、層次化深色底板、等寬與對齊數字字體 `tabular-nums`、柔和焦點光暈與微互動動畫）。
- 將原本均等寬度的 `.grid` 重構為 Bento Grid 排版架構：在 1920x1080 (FHD) 桌機螢幕下，將「1. 車位管理看板」設為高密度緊湊排列（每排 8–12 個車位格）並與高頻操作區合理分配欄寬，「6. 營收與使用率報表」跨欄展開。
- 強化表單與 `<select>` 下拉選單的寬度與字級配置，確保在 1920x1080 下所有選項文字不被裁切。
- 保留既有的微動畫回饋與 2、3、4 號區塊獨立錯誤提示橫幅（錯誤時不覆蓋試算金額或明細卡片）。
- 不更動任何後端 Java 商業邏輯、API 端點與資料格式。

## Capabilities

### New Capabilities
- `web-dashboard-styling`: 定義智慧停車場前端儀表板之深色中控台視覺規範、1920x1080 Bento Grid 排版、緊湊車位看板、下拉選單防裁切與錯誤橫幅保留行為。

### Modified Capabilities
<!-- 無既有主規格需修改 -->

## Impact

- 僅修改 `src/main/resources/static/index.html`（主要為 `<style>` 與少量版面容器屬性）。
- `src/main/java/com/parking/**`（含 `ParkingWebServer.java` 與 7 個核心服務）完全不變，不影響 JUnit 測試、JaCoCo 覆蓋率與 PMD 檢查結果。
