# Proposal

## Why

本專案為軟體測試期末專題，需實作一個具備豐富商業邏輯、明確邊界條件與狀態轉換的 Java 停車場繳費管理系統，以驗證軟體測試設計（等價類、邊界值、決策表、狀態轉換）、JUnit 自動化測試（>= 50 測試、JaCoCo Branch Coverage >= 90%）、PMD 靜態分析與程式碼度量（MetricsReloaded WMC > 200）的實務能力。

## What Changes

- 採用 **本機 HTML Web 互動介面（JDK 內建 `HttpServer`）+ 分層式核心領域/服務架構**，將所有商業邏輯集中於純 Java 的 Domain / Service 層，確保高可測性與高分支覆蓋率。
- 建置 7 個具明確業務價值的停車場管理與計費模組（超越「> 5 個有意義功能」要求）。
- 規劃測試設計對照與 Bug & Fix 追蹤機制（>= 10 個典型邏輯缺陷與修復紀錄），並整合 Maven（Surefire、JaCoCo、PMD）產出完整報告。

## Capabilities

### New Capabilities
- `parking-spot-management`: 車位類型（一般汽車、機車、身障優先、電動車充電位）配置、即時剩餘車位查詢與車位狀態切換（空閒/佔用/維護中）。
- `vehicle-entry-ticketing`: 車牌格式驗證、重複入場與黑名單攔截、入場時間紀錄與票券（Ticket）核發。
- `dynamic-billing-engine`: 停車時長與費用計算，涵蓋 15 分鐘入場寬限期、30 分鐘計費單位、車種與平假日費率、日間/夜間時段、電動車充電費與跨日每日收費上限。
- `discount-and-membership`: 月租會員資格與效期判定、商場消費折抵時數、身障/早鳥優惠，以及多種優惠互斥與疊加規則。
- `payment-and-exit-grace`: 現金與電子支付結帳（含找零與失敗處理）、繳費後 15 分鐘離場緩衝期，以及超時轉為 `OVERSTAY` 補繳差額的狀態轉換。
- `exception-and-lost-ticket`: 遺失票券補登與罰金計算、黑名單欠費攔截與無效時間區間（出場早於入場）防呆處理。
- `revenue-reporting`: 依日期區間、車種與支付方式統計營收總額、交易筆數與車位使用率報表。

### Modified Capabilities
<!-- 無既有規格修改 -->

## Impact

- **專案結構**：將現有單一 `src/Main.java` 重構為 Maven 標準目錄結構（`src/main/java`、`src/test/java`），並提供本機 HTML Web 介面入口（`ParkingWebServer`）。
- **建置與報告工具**：後續將依課程設定 `pom.xml`，整合 JUnit 5、Maven Surefire、JaCoCo 與 PMD，並搭配 IntelliJ MetricsReloaded 量測 WMC。
