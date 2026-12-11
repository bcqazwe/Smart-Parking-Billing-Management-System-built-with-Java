# Design

## Context

本系統為以軟體測試為核心目標的 Java 應用程式（見 `proposal.md`）。目前專案僅有單一 `src/Main.java`，尚未建立 Maven 設定。為達成 `Surefire >= 50` 單元測試、`JaCoCo Branch Coverage >= 90%`、`PMD` 靜態審查與 `MetricsReloaded WMC > 200` 指標，必須將商業邏輯與互動介面徹底解耦。

## Goals / Non-Goals

**Goals:**
- 建立清晰的分層架構：`web`（純 HTTP/HTML 互動介面，無商業邏輯）與 `domain` / `service`（純商業邏輯，無 I/O 依賴）。
- 所有時間相關邏輯透過可注入的時鐘（`java.time.Clock` 或明確傳入 `LocalDateTime`）設計，確保跨日、寬限期、緩衝超時皆可 100% 決定性地進行單元測試。
- 讓 `WMC > 200` 自然來自 7 個模組的真實決策與狀態邏輯，而非無意義的巢狀程式碼。
- 建立可追蹤的「測試設計矩陣」與「Bug & Fix >= 10」紀錄流程。

**Non-Goals:**
- 不實作 Swing / JavaFX 圖形化介面（避免無測試價值的 UI 事件分支拉低 JaCoCo 覆蓋率）。
- 不串接真實資料庫或外部金流 API（採用記憶體儲存庫 Repository + 介面模擬支付閘道）。
- 本階段不直接撰寫實作程式碼，僅完成規劃與規格定義。

## Decisions

1. **分層與套件結構（Layered Package Architecture）**
   - `com.parking.model`：`VehicleType`、`SpotType`、`SpotStatus`、`TicketStatus`、`ParkingSpot`、`Ticket`、`Membership`、`PaymentRecord` 等不可變或具明確狀態轉換的領域物件。
   - `com.parking.repository`：介面與記憶體實作（`SpotRepository`、`TicketRepository`、`MemberRepository`、`PaymentRepository`、`BlacklistRepository`），方便單元測試隔離。
   - `com.parking.service`：核心商業邏輯（`SpotService`、`EntryService`、`BillingService`、`DiscountService`、`PaymentService`、`ExceptionService`、`ReportService`）。
   - `com.parking.web`：`ParkingWebServer`（使用 Java 21 內建 `com.sun.net.httpserver.HttpServer` 提供 `src/main/resources/static/index.html` 與 JSON API 串接 7 個核心服務，並於 `pom.xml` JaCoCo 設定排除 `com/parking/web/**`）。
   - *替代方案*：將邏輯寫在 `Main` 或 Swing GUI 中。因會嚴重拉低分支覆蓋率且違反單一職責與 PMD 規範，故不採用。

2. **時間相依性處理（Deterministic Time）**
   - 計費、寬限期、會員效期、超時緩衝一律接受明確的 `LocalDateTime` 或使用注入的 `Clock`。
   - *理由*：避免在測試中使用 `Thread.sleep()` 或依賴系統當下時間，確保 50+ 單元測試快速且穩定。

3. **測試設計技術與報告整合（Testing & Metrics Alignment）**
   - **等價類與邊界值（EP / BVA）**：使用 JUnit 5 `@ParameterizedTest`（`@CsvSource`）測試入場 14/15/16 分鐘、30 分鐘進位邊界、會員到期日前後一天、每日上限邊界。
   - **決策表（Decision Table）**：針對 `DiscountService` 的「會員 x 身障 x 早鳥 x 消費折抵」組合建立決策表測試。
   - **狀態轉換（State Transition）**：針對 `Ticket` 的 `PARKED -> PAID -> EXITED`、`PAID -> OVERSTAY -> PAID`、`PARKED -> LOST -> EXITED` 撰寫完整狀態路徑測試。
   - **度量工具配置**：透過 Maven `pom.xml` 管理 JUnit 5 (`maven-surefire-plugin`)、`jacoco-maven-plugin`（Branch >= 90%）、`maven-pmd-plugin`；`WMC > 200` 則由 IntelliJ `MetricsReloaded` 外掛於 `src/main/java` 量測。

## Risks / Trade-offs

- **PMD 規則過嚴導致大量警示** → 撰寫 Service 時保持方法單一職責、避免過深巢狀與魔術數字（改用常數或 Enum），並於設定完 Maven 後提早執行 `mvn pmd:check` 修正。
- **跨日與夜間時段計費邏輯複雜度高** → 將計費拆為「單日分段計算」與「時段費率查詢」兩個純函式，降低單一方法認知負擔同時保留合理的 `v(G)` 貢獻與高可測性。
- **Maven 設定尚未就緒** → 先依課程投影片完成 `pom.xml` 範本建立並驗證 `mvn test` 與報告產出，再全面展開實作與測試。
