# Parking Management System（停車場繳費管理系統）

本專案為軟體測試期末專題，採用 **分層式核心領域／服務架構 + 本機 HTML Web 互動介面（JDK `HttpServer`）**，將所有停車計費、優惠折抵、狀態轉換與報表邏輯集中於純 Java 的 Domain / Service 層，以驗證等價類、邊界值、決策表、狀態轉換等測試設計技術與自動化品質度量（JUnit 5、JaCoCo、PMD、MetricsReloaded）。

---

## 環境需求

- **JDK**：Java 21（`pom.xml` 設定 `maven.compiler.source/target = 21`）
- **建置工具**：Apache Maven 3.x（或使用 IntelliJ IDEA 內建 Maven）
- **測試與品質工具**（已整合於 `pom.xml`）：
  - JUnit 5（`junit-jupiter` 5.11.3）
  - Maven Surefire Plugin（3.5.2）
  - JaCoCo Maven Plugin（0.8.12）
  - Maven PMD Plugin（3.26.0）

---

## 建置與測試指令

> 若使用終端機執行，建議加上 `-B`（Batch mode）參數以避免進度條輸出干擾；若本機未設定全域 `mvn` 環境變數，可改用 IntelliJ IDEA 內建的 `mvn.cmd` 或 IDE Maven 工具視窗執行。

```bash
# 編譯主程式
mvn compile -B

# 編譯測試程式
mvn test-compile -B

# 執行 JUnit 5 單元測試並產出 JaCoCo 覆蓋率報告
mvn test -B

# 單獨產出 JaCoCo 報告（輸出位於 target/site/jacoco/index.html）
mvn jacoco:report -B

# 執行 PMD 靜態程式碼品質檢查
mvn pmd:check -B
```

---

## 模組架構與分工說明

專案採用 `com.parking` 分層套件架構：

| 套件 | 職責說明 | 主要類別 |
| :--- | :--- | :--- |
| `com.parking.model` | 領域列舉與資料模型（狀態、票券、車位、會員、繳費紀錄） | `VehicleType`、`SpotType`、`SpotStatus`、`TicketStatus`、`PaymentMethod`、`ParkingSpot`、`Ticket`、`Membership`、`PaymentRecord` |
| `com.parking.repository` | 記憶體儲存庫，負責資料保存與查詢 | `SpotRepository`、`TicketRepository`、`BlacklistRepository`（後續將補齊 `MemberRepository`、`PaymentRepository`） |
| `com.parking.service` | 核心商業邏輯層（無 I/O 依賴，支援注入 `Clock` / `LocalDateTime`） | `SpotService`、`EntryService`、`BillingService`（及規劃中之 `DiscountService`、`PaymentService`、`ExceptionService`、`ReportService`） |
| `com.parking.web` *(規劃中)* | 本機 HTTP 伺服器與 HTML 前端介面，僅負責 API 轉發與畫面呈現 | `ParkingWebServer`、`src/main/resources/static/index.html` |

---

## 實作進度總覽（對應 `openspec/changes/parking-payment-system/tasks.md`）

### 已實現項目（5 / 14）
- **1.1 Maven 專案建置**：完成 `pom.xml` 設定，整合 JUnit 5、Surefire、JaCoCo 與 PMD 外掛。
- **1.2 分層套件與領域模型**：建立 `com.parking` 分層目錄與 `com.parking.model` 全部列舉與資料類別。
- **2.1 車位管理與儲存庫**：實作 `SpotRepository`、`TicketRepository`、`BlacklistRepository` 與 `SpotService`（車位分配、離場釋放、維護切換），並完成 `RepositoryTest`（3 例）與 `SpotServiceTest`（8 例）。
- **2.2 車輛入場模組**：實作 `EntryService`（車牌格式驗證、黑名單攔截、重複入場防呆、票券核發），並完成 `EntryServiceTest`（19 例 EP/BVA 參數化與狀態測試）。
- **3.1 動態計費引擎**：實作 `BillingService`（15 分鐘寬限期、30 分鐘進位、車種／平假日／日夜間費率、跨日每日上限、電動車充電費），並完成 `BillingServiceTest`（25 例 `@ParameterizedTest` 與邊界測試）。

### 未實現項目（9 / 14）
- **3.2 `DiscountService`**：月租會員效期判定、消費折抵券最低 0 元保護、身障／早鳥與消費折抵互斥擇優及決策表測試。
- **4.1 `PaymentService`**：現金找零、不足額拒絕、電子支付失敗處理、15 分鐘離場緩衝與 `OVERSTAY` 補繳狀態轉換測試。
- **4.2 `ExceptionService`**：遺失票券補登罰金結算、無效時間區間防呆、黑名單管理與異常路徑測試。
- **5.1 `ReportService`**：依日期區間、車種、支付方式統計營收與車位使用率計算（含除以零防護）及測試。
- **5.2 HTML Web 互動介面**：實作 `com.parking.web.ParkingWebServer`（JDK `HttpServer`）與前端 `index.html` 串接 7 個核心服務，並更新 `pom.xml` JaCoCo 排除 `com/parking/web/**`。
- **6.1 ～ 6.4 品質度量與報告驗證**：確認測試總數 `>= 50`（目前已達 55 例）、JaCoCo Branch Coverage `>= 90%`、`mvn pmd:check` 通過、MetricsReloaded `WMC > 200` 及整理 `>= 10` 個 Bug & Fix 紀錄與測試設計規劃表。
