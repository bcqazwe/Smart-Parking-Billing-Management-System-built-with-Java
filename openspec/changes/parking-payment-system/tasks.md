# Tasks

## 1. Maven 與專案基礎架構建置

- [x] 1.1 依課程投影片規格建立 `pom.xml`（整合 JUnit 5、Maven Surefire、JaCoCo、PMD 外掛），執行 `mvn test-compile` 驗證編譯通過
- [x] 1.2 建立 `com.parking` 分層套件目錄（`model`、`repository`、`service`、`cli`）與領域列舉/資料類別（`VehicleType`、`SpotType`、`SpotStatus`、`TicketStatus`、`ParkingSpot`、`Ticket`、`Membership`、`PaymentRecord`），執行 `mvn compile` 驗證無編譯錯誤

## 2. 車位管理與車輛入場模組

- [x] 2.1 實作記憶體儲存庫（`SpotRepository`、`TicketRepository`、`BlacklistRepository`）與 `SpotService`（分配、釋放、維護狀態切換），並撰寫 JUnit 單元測試驗證車位數量邊界與狀態轉換通過
- [x] 2.2 實作 `EntryService`（車牌格式驗證、黑名單攔截、重複入場防呆、票券核發），並以等價類與邊界值撰寫 JUnit 單元測試驗證各錯誤與成功情境通過

## 3. 動態計費與優惠折抵模組

- [x] 3.1 實作 `BillingService`（15 分鐘寬限期、30 分鐘進位、車種與平假日費率、日間/夜間費率、跨日每日上限與電動車充電費），並以 `@ParameterizedTest` 覆蓋所有時間邊界與跨日案例通過
- [ ] 3.2 實作 `DiscountService`（月租會員效期判定、消費折抵券最低 0 元保護、身障/早鳥與消費折抵互斥擇優），並依決策表撰寫 JUnit 單元測試驗證所有組合通過

## 4. 繳費、離場緩衝與異常處理模組

- [ ] 4.1 實作 `PaymentService`（現金找零、不足額拒絕、電子支付失敗處理、15 分鐘離場緩衝與 `OVERSTAY` 補繳狀態轉換），並撰寫完整狀態轉換 JUnit 單元測試通過
- [ ] 4.2 實作 `ExceptionService`（遺失票券補登罰金結算、無效時間區間防呆、黑名單管理），並撰寫 JUnit 單元測試驗證各異常路徑通過

## 5. 營收報表與 HTML Web 互動介面

- [ ] 5.1 實作 `ReportService`（依日期區間、車種、支付方式統計營收與車位使用率計算含除以零防護），並撰寫 JUnit 單元測試驗證報表統計正確通過
- [ ] 5.2 實作 `com.parking.web.ParkingWebServer`（JDK `HttpServer`）與前端 `index.html` 串接 7 個核心服務，並更新 `pom.xml` JaCoCo 排除 `com/parking/web/**`；啟動本機伺服器於瀏覽器驗證入場、計費、優惠、繳費、遺失補登與報表查詢流程運作正常

## 6. 品質度量、測試設計報告與 Bug & Fix 驗證

- [ ] 6.1 執行 `mvn test` 確認 Surefire 單元測試總數 `>= 50` 且全部通過
- [ ] 6.2 執行 `mvn jacoco:report` 驗證核心商業邏輯 Branch Coverage `>= 90%`，補足未覆蓋分支之測試案例
- [ ] 6.3 執行 `mvn pmd:check`（或產出 PMD 報告）並修正所有違規警告，確保 PMD 報告通過
- [ ] 6.4 使用 IntelliJ MetricsReloaded 量測專案總 `WMC > 200`，並整理 `>= 10` 個「Bug & Fix」紀錄與測試設計規劃表
