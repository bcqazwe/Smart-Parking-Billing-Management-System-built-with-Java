# Parking Management System（停車場繳費管理系統）

> **軟體品質保證（SQA）期末專題正式專案說明文件**  
> 本系統採用 **分層式核心領域／服務架構 + 內建 JDK `HttpServer` 網頁後台管理介面**，將停車計費、優惠折抵、繳費狀態轉換、異常處理與營收報表邏輯集中於純 Java 的 Domain / Service 層，並透過 JUnit 5、JaCoCo、PMD 與 MetricsReloaded 進行完整的自動化測試設計與靜態／動態品質度量。

---

## 目錄

1. [專案簡介與核心功能（1–6 號功能）](#1-專案簡介與核心功能16-號功能)
2. [技術棧與專案目錄結構](#2-技術棧與專案目錄結構)
3. [核心計費與優惠規則摘要](#3-核心計費與優惠規則摘要)
4. [環境需求與快速開始（執行方式）](#4-環境需求與快速開始執行方式)
5. [軟體品質保證（SQA）成果總覽](#5-軟體品質保證sqa成果總覽)
6. [測試設計策略與 Bug & Fix 摘要](#6-測試設計策略與-bug--fix-摘要)
7. [團隊資訊、分工與報告影片](#7-團隊資訊分工與報告影片)

---

## 1. 專案簡介與核心功能（1–6 號功能）

本專案旨在建構一套高可靠度、易於測試驗證的智慧停車場繳費管理系統。系統將核心商業邏輯與 I/O 介面解耦，所有核心服務皆不依賴外部資料庫或網路框架，並支援注入時間（`Clock` / `LocalDateTime`）與支付閘道介面（`ElectronicPaymentGateway`），以利邊界條件與異常情境之可重複驗證。

### 核心模組與 Service 功能對照表

| 功能編號 | 核心服務 | 模組名稱 | 功能說明與設計特色 |
| :---: | :--- | :--- | :--- |
| **1** | `SpotService` | 車位管理服務 | 依車種自動對應車位類型（`REGULAR`、`MOTORCYCLE`、`EV_CHARGING`）或指定身障優先車位（`ACCESSIBLE`）進行分配；支援離場釋放、維護狀態切換（佔用中不可維護、維護中不可重複設定）與各區可用／佔用／非維護車位統計。 |
| **2** | `EntryService` | 車輛入場服務 | 執行車牌格式驗證與正規化（自動去除空白轉大寫、長度 4–10 碼、英數與單一連字號檢查）；攔截黑名單欠費車輛並提示未繳金額；防止同車牌重複入場；支援 `Clock` 注入與身障優先車位票券核發。 |
| **3** | `BillingService` | 動態計費引擎 | 實作 15 分鐘入場寬限期、30 分鐘進位計費單位、車種／平假日／日夜間差別費率、跨日分段與單日上限計算（跨時段邊界自動取較低費率），以及電動車充電費與充飽後超時佔用費計算。 |
| **4** | `DiscountService` | 優惠與會員折抵服務 | 支援月租會員效期判定（到期日當天含有效，免收純停車費但電動車充電費仍須另計）、商場消費折抵券換算（0–3 小時，最低 0 元保護）、身障 50% 折扣與平日早鳥 20% 折扣，並對非會員執行「互斥擇優」（取應付金額最低者）。 |
| **5** | `PaymentService` | 繳費與離場緩衝服務 | 處理 `CASH`（實收找零、不足額拒絕）與 `ELECTRONIC`（串接 `ElectronicPaymentGateway` 授權與失敗處理）兩種支付方式；支援繳費後 15 分鐘離場緩衝，逾時自動轉為 `OVERSTAY` 並可於補繳時扣除已繳金額。 |
| **6** | `ExceptionService` & `ReportService` | 異常處理與營運報表服務 | **`ExceptionService`**：提供遺失票券標記（`LOST`）、補登結清（停車／充電費 + 固定罰金，含儲存失敗回滾機制）、無效時間區間防呆與黑名單管理。<br>**`ReportService`**：依起訖日期彙總總營收、交易筆數、各車種與支付方式營收明細，並計算分區／全場車位使用率（含可用車位為 0 之除以零防護）。 |

---

## 2. 技術棧與專案目錄結構

### 技術棧

| 類別 | 技術／工具 | 版本／說明 |
| :--- | :--- | :--- |
| **程式語言** | Java | **JDK 21**（`maven.compiler.source/target = 21`） |
| **建置工具** | Apache Maven | `pom.xml` 管理相依套件與外掛生命週期 |
| **單元測試** | JUnit 5（Jupiter） | `5.11.3`（搭配 `maven-surefire-plugin` `3.5.2`，支援 `@ParameterizedTest`） |
| **測試覆蓋率** | JaCoCo | `jacoco-maven-plugin` `0.8.12`（排除純 I/O 之 `com/parking/cli/**` 與 `com/parking/web/**`） |
| **靜態程式碼分析** | PMD | `maven-pmd-plugin` `3.26.0`（內建 PMD `7.7.0` 規則檢查） |
| **程式碼複雜度度量** | MetricsReloaded | IntelliJ IDEA 外掛，量測循環複雜度 $v(G)$、WMC 與認知複雜度（CogC） |
| **網頁後台介面** | JDK 內建 `HttpServer` + 原生前端 | `com.sun.net.httpserver.HttpServer` 搭配 HTML / CSS / JavaScript（`index.html`） |

### 專案目錄樹狀圖

```text
java_software_final/
├── pom.xml                                      # Maven 建置與 JUnit 5 / JaCoCo / PMD 設定檔
├── README.md                                    # 專案正式說明文件（本文件）
├── docs/
│   └── images/                                  # [待填寫] SQA 報告與網頁介面截圖目錄
└── src/
    ├── main/
    │   ├── java/com/parking/
    │   │   ├── model/                           # 領域模型與列舉
    │   │   │   ├── Membership.java              # 月租會員資料與效期判定
    │   │   │   ├── ParkingSpot.java             # 車位實體
    │   │   │   ├── PaymentMethod.java           # 支付方式（CASH, ELECTRONIC）
    │   │   │   ├── PaymentRecord.java           # 繳費交易紀錄
    │   │   │   ├── SpotStatus.java              # 車位狀態（AVAILABLE, OCCUPIED, MAINTENANCE）
    │   │   │   ├── SpotType.java                # 車位類型（REGULAR, MOTORCYCLE, ACCESSIBLE, EV_CHARGING）
    │   │   │   ├── Ticket.java                  # 停車票券實體
    │   │   │   ├── TicketStatus.java            # 票券狀態（PARKED, PAID, OVERSTAY, EXITED, LOST）
    │   │   │   └── VehicleType.java             # 車種（CAR, MOTORCYCLE, ELECTRIC_CAR）
    │   │   ├── repository/                      # 記憶體資料儲存庫（In-Memory CRUD）
    │   │   │   ├── BlacklistRepository.java
    │   │   │   ├── MemberRepository.java
    │   │   │   ├── PaymentRepository.java
    │   │   │   ├── SpotRepository.java
    │   │   │   └── TicketRepository.java
    │   │   ├── service/                         # 核心商業邏輯層
    │   │   │   ├── BillingService.java          # 動態計費與充電費引擎
    │   │   │   ├── DiscountService.java         # 會員與優惠互斥擇優
    │   │   │   ├── ElectronicPaymentGateway.java# 電子支付閘道介面
    │   │   │   ├── EntryService.java            # 車牌驗證與入場管理
    │   │   │   ├── ExceptionService.java        # 遺失票券與黑名單異常處理
    │   │   │   ├── PaymentService.java          # 結帳付款與離場緩衝
    │   │   │   ├── ReportService.java           # 營收彙總與使用率報表
    │   │   │   └── SpotService.java             # 車位分配與維護管理
    │   │   └── web/
    │   │       └── ParkingWebServer.java        # JDK HttpServer 網頁伺服器（預設埠號 8080）
    │   └── resources/static/
    │       └── index.html                       # 停車場後台管理單頁式網頁介面
    └── test/java/com/parking/                   # JUnit 5 單元測試套件（共 129 個測試案例）
        ├── model/
        │   └── MembershipTest.java              # 2 例
        ├── repository/
        │   └── RepositoryTest.java              # 8 例
        └── service/
            ├── BillingServiceTest.java          # 30 例
            ├── DiscountServiceTest.java         # 29 例
            ├── EntryServiceTest.java            # 21 例
            ├── ExceptionServiceTest.java        # 9 例
            ├── PaymentServiceTest.java          # 13 例
            ├── ReportServiceTest.java           # 8 例
            └── SpotServiceTest.java             # 9 例
```

---

## 3. 核心計費與優惠規則摘要

以下規則與數值皆直接對應 `BillingService.java`、`DiscountService.java`、`PaymentService.java` 與 `ExceptionService.java` 內定義之常數與實作邏輯。

### 車種計費費率表（每 30 分鐘為一計費單位）

| 車種（`VehicleType`） | 平日日間費率<br>(`08:00–22:00`) | 平日夜間費率<br>(`22:00–08:00`) | 平日單日上限 | 假日日間費率<br>(`08:00–22:00`) | 假日夜間費率<br>(`22:00–08:00`) | 假日單日上限 |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **一般汽車 (`CAR`)** | 20 元 / 30 分 | 10 元 / 30 分 | **240 元** | 30 元 / 30 分 | 15 元 / 30 分 | **360 元** |
| **電動車 (`ELECTRIC_CAR`)** | 25 元 / 30 分 | 15 元 / 30 分 | **300 元** | 35 元 / 30 分 | 20 元 / 30 分 | **420 元** |
| **機車 (`MOTORCYCLE`)** | 10 元 / 30 分 | 5 元 / 30 分 | **50 元** | 15 元 / 30 分 | 10 元 / 30 分 | **80 元** |

> **計費補充說明**：
> - **平假日定義**：週一至週五為平日，週六與週日（`SATURDAY`、`SUNDAY`）為假日。
> - **日夜間定義**：`08:00`（含）至 `22:00`（不含）為日間；其餘時段為夜間。
> - **跨時段與跨日**：以 30 分鐘為計費區間無條件進位；若單一 30 分鐘區間跨越日夜交界，取該區間內較低費率計價；跨日停車則依各日獨立累計並套用當日上限。

### 寬限期、充電費、超時與遺失罰金常數表

| 項目 | 程式碼常數名稱 | 規則／數值 | 備註說明 |
| :--- | :--- | :---: | :--- |
| **入場寬限時間** | `BillingService.ENTRY_GRACE_MINUTES` | **15 分鐘** | 停車時間 $\le 15$ 分鐘者免費（`0` 元） |
| **計費時間單位** | `BillingService.BILLING_UNIT_MINUTES` | **30 分鐘** | 超過寬限期後以 30 分鐘無條件進位 |
| **電動車充電費率** | `BillingService.CHARGING_RATE_PER_KWH` | **10 元 / kWh** | 依充電度數四捨五入取整數 |
| **充電超時寬限期** | `BillingService.CHARGING_OVERTIME_GRACE_MINUTES` | **15 分鐘** | 充飽後 15 分鐘內不加收佔用費 |
| **充電超時佔用費** | `BillingService.CHARGING_OVERTIME_RATE_PER_UNIT` | **50 元 / 30 分** | 超過寬限期後每 30 分鐘（無條件進位）加收 50 元 |
| **繳費後離場緩衝** | `PaymentService.POST_PAYMENT_GRACE_MINUTES` | **15 分鐘** | 結帳後超過 15 分鐘未離場將轉為 `OVERSTAY` 並需補繳差額 |
| **遺失票券罰金** | `ExceptionService.LOST_TICKET_PENALTY` | **500 元** | 固定罰金，另需加上實際停車費與充電費 |

### 優惠折抵規則摘要

| 優惠類型 | 程式碼常數／條件 | 折抵內容 | 適用與互斥原則 |
| :--- | :--- | :--- | :--- |
| **月租會員** | `Membership.isActiveOn(checkoutDate)` | **純停車費全免（0 元）** | 到期日當天含有效；**電動車充電費仍須另計**。 |
| **身障優惠** | `DiscountService.DISABLED_DISCOUNT_PERCENT` | **純停車費 50% 折扣** | 僅針對純停車費折抵，與早鳥、消費折抵互斥擇優。 |
| **平日早鳥優惠** | `EARLY_BIRD_CUTOFF` (`08:00`) / `20%` | **純停車費 20% 折扣** | 限週一至週五 `08:00`（不含）前入場。 |
| **商場消費折抵** | `RECEIPT_TIER_1/2/3_AMOUNT` (`500` / `1000` / `2000`) | **折抵 1 / 2 / 3 小時停車費** | 依入場時段小時費率折抵，具**最低 0 元保護**（不倒貼）。 |

> **互斥擇優原則**：若非月租會員同時符合多種優惠資格，系統於「身障優惠」、「平日早鳥」、「商場消費折抵」中自動計算並套用**應付金額最低**之單一方案。

---

## 4. 環境需求與快速開始（執行方式）

### 環境需求
- **JDK**：Java 21（建議 Oracle JDK 21 或 Eclipse Temurin 21）
- **建置工具**：Apache Maven 3.x（或使用 IntelliJ IDEA 內建 Maven）
- **瀏覽器**：支援現代標準之瀏覽器（Chrome / Edge / Firefox），用於操作網頁後台

### 4.1 啟動網頁後台管理系統

系統內建 `ParkingWebServer`（預設監聽 `8080` 埠號，啟動時會自動載入初始車位、會員與黑名單範例資料）。

#### 方式一：透過 IntelliJ IDEA 啟動（推薦）
1. 開啟專案並等待 Maven 同步完成。
2. 開啟 `src/main/java/com/parking/web/ParkingWebServer.java`。
3. 點擊 `main` 方法旁的綠色執行箭頭（Run `ParkingWebServer.main()`）。
4. 開啟瀏覽器前往預設網址：**`http://localhost:8080/`**。

#### 方式二：透過命令列啟動
```bash
# 編譯主程式
mvn compile -B

# 啟動內建 HttpServer（預設埠號 8080，可於後方傳入自訂埠號參數）
java -cp target/classes com.parking.web.ParkingWebServer
```
啟動成功後，終端機將顯示：`Parking Management Web Server started at: http://localhost:8080/`。

### 4.2 執行單元測試與產生 JaCoCo 覆蓋率報告

```bash
# 清除舊建置、執行全部 JUnit 5 單元測試並產出 JaCoCo 報告
mvn clean test jacoco:report -B
```
- **測試結果報告**：位於 `target/surefire-reports/`
- **JaCoCo HTML 報告**：開啟 `target/site/jacoco/index.html` 即可檢視各套件與類別之覆蓋率明細。

### 4.3 執行 PMD 靜態程式碼檢查

```bash
# 產生 PMD 靜態分析報告（XML / HTML）
mvn pmd:pmd -B

# 執行 PMD 檢查並於終端機印出違規項目
mvn pmd:check -B

# （選用）產生完整 Maven Site 報告（含 PMD 與相關報表）
mvn site -B
```
- **PMD 報告位置**：`target/site/pmd.html` 與 `target/pmd.xml`。

---

## 5. 軟體品質保證（SQA）成果總覽

### 品質度量指標實測表

| 品質構面 | 量測工具 | 實測指標數值 | 達標狀況／說明 |
| :--- | :--- | :--- | :--- |
| **單元測試通過率** | JUnit 5 / Surefire (`3.5.2`) | **129 / 129 通過**（0 Failures, 0 Errors, 0 Skipped） | 涵蓋 9 個測試類別（Model、Repository 與全部 7 個 Service）。 |
| **指令覆蓋率** | JaCoCo (`0.8.12`) | **97%**（`77 / 3,006` missed，覆蓋 `2,929`） | 已排除純 I/O 之 `com/parking/web/**` 與 `com/parking/cli/**`。 |
| **分支覆蓋率** | JaCoCo (`0.8.12`) | **99%**（`1 / 277` missed，覆蓋 `276`） | 遠高於專題設定之 `>= 90%` 門檻。 |
| **靜態程式碼檢查** | PMD (`7.7.0`) | **0 violations** | 已修復 `ReportService.java` 中之 2 處 `UselessParentheses` 違規。 |
| **循環與認知複雜度** | MetricsReloaded | **Total $v(G)$ (WMC) = 442**<br>**Average $v(G)$ = 1.73**<br>**CogC Total = 216** | 系統整體邏輯規模充足（WMC > 200），且平均方法複雜度維持低耦合高內聚（1.73）。 |

### SQA 報告與系統畫面截圖

> `[待填寫]` 請將實際截圖檔案放置於 `docs/images/` 目錄下，並確認檔名與下方路徑一致：

- **JaCoCo 測試覆蓋率報告總覽**：  
  `![JaCoCo Coverage Report](docs/images/jacoco.png)`
- **PMD 7.7.0 靜態分析零違規結果**：  
  `![PMD Check Result](docs/images/pmd.png)`
- **MetricsReloaded 複雜度度量報表**：  
  `![MetricsReloaded Report](docs/images/metrics.png)`
- **ParkingWebServer 網頁後台管理介面**：  
  `![Web Management UI](docs/images/web-ui.png)`

---

## 6. 測試設計策略與 Bug & Fix 摘要

### 測試設計方法說明

1. **等價類分割（Equivalence Partitioning, EP）**：
   - 車牌驗證（有效格式、含空白／小寫正規化、非法字元、空白／`null`）。
   - 車種與車位類型對應（`CAR` / `ELECTRIC_CAR` / `MOTORCYCLE` 與身障優先車位）。
   - 支付方式（現金與電子支付）與商場消費金額級距（`< 500`、`500–999`、`1000–1999`、`>= 2000`）。
2. **邊界值分析（Boundary Value Analysis, BVA）**：
   - 入場寬限期邊界：`15` 分鐘（免費）vs `16` 分鐘（計 1 單位）。
   - 計費進位與日夜間交界：`07:59` / `08:00` / `21:59` / `22:00`、跨日 `23:45` 至隔日 `00:15`、每日上限邊界。
   - 離場緩衝邊界：繳費後 `15` 分鐘（正常離場 `EXITED`）vs `16` 分鐘（轉為 `OVERSTAY` 需補繳）。
   - 會員效期與車牌長度邊界：到期日當天（有效）vs 隔天（過期）、車牌長度 `3` / `4` / `10` / `11` 碼。
3. **決策表與狀態轉換測試（Decision Table & State Transition）**：
   - 優惠互斥擇優組合（會員 vs 身障 vs 早鳥 vs 消費折抵，含電動車充電費不可折抵驗證）。
   - 票券生命週期：`PARKED -> PAID -> EXITED`、`PARKED -> PAID -> OVERSTAY -> PAID -> EXITED`、`PARKED -> LOST -> EXITED`。
4. **例外處理與防呆測試（Exception & Defensive Testing）**：
   - 時間反轉（`exitTime < entryTime`）、負數金額／充電度數、`null` 參數、現金不足額、電子支付閘道拒絕、黑名單重複入場攔截、`ReportService` 車位總數為 0 之除以零防護。
5. **Repository CRUD 分支覆蓋**：
   - 針對 5 個 Repository 補齊 `findById`、`findAll`、重複／不存在鍵值查詢與刪除分支測試，將全專案分支覆蓋率推進至 99%。

### Bug & Fix 紀錄表

| 編號 | 發現階段／來源 | 問題描述（Bug / Defect） | 影響範圍 | 修正方式（Fix） | 狀態 |
| :---: | :--- | :--- | :--- | :--- | :---: |
| **#01** | 單元測試 (`BillingServiceTest`) | `Duration.toMinutes()` 無條件捨去秒數，導致 15 分 30 秒仍被判為寬限期免費（超過 30 分鐘整數倍亦少算單位）。 | `BillingService.java` | 改以 `Duration.getSeconds()` 計算總秒數判斷寬限期與 30 分鐘無條件進位單位。 | 已修正 |
| **#02** | 單元測試 (`BillingServiceTest`) | 跨日／夜間交界（如 21:45–22:15）僅依區間起點計費，導致後半段夜間仍全額套用日間費率。 | `BillingService.java` | 比較區間起訖點（`blockStart` 與 `blockEnd.minusNanos(1)`）費率，取較優惠的最低費率。 | 已修正 |
| **#03** | 單元測試 (`BillingServiceTest`) | `calculateChargingFee` 僅檢查 `kwh < 0`，未攔截 `Double.NaN` 與 `Double.POSITIVE_INFINITY`。 | `BillingService.java` | 改用 `!Double.isFinite(kwh) \|\| kwh < 0` 檢查並拋出 `IllegalArgumentException`。 | 已修正 |
| **#04** | 單元測試 (`DiscountServiceTest`) | `isActiveMember` 未正規化車牌直接查詢，導致含空白或小寫車牌比對失敗回傳 `false`。 | `DiscountService.java`、`MemberRepository.java` | 儲存與查詢前統一以 `trim().toUpperCase(Locale.ROOT)` 正規化車牌，空字串回傳 `false`。 | 已修正 |
| **#05** | 單元測試 (`DiscountServiceTest`) | `evaluateBestDiscount` 未檢查時間順序，導致離場時間早於入場時間時仍正常計費。 | `DiscountService.java` | 加入 `exitTime.isBefore(entryTime)` 檢核，不合法時拋出 `IllegalArgumentException`。 | 已修正 |
| **#06** | 單元測試 (`PaymentServiceTest`) | `pay` 寫入 `ticketRepository` 後若 `paymentRepository.save` 失敗，未回滾票券狀態與已繳金額。 | `PaymentService.java` | 交易前備份票券原欄位並以 `ticketSaved` 追蹤，失敗時還原票券並寫回 `ticketRepository`。 | 已修正 |
| **#07** | 單元測試 (`PaymentServiceTest`) | `processExit` 轉 `OVERSTAY` 時未記錄超時時間，導致 `pay` 補繳僅檢核 `paidTime` 而放行過早補繳時間。 | `Ticket.java`、`PaymentService.java` | `Ticket` 新增 `overstayTime` 欄位；`processExit` 記錄該時間，`pay` 檢核補繳不得早於 `paidTime` 與 `overstayTime`。 | 已修正 |
| **#08** | 單元測試 (`ExceptionServiceTest`) | `settleLostTicket` 於 `releaseSpot` 失敗時僅回滾 `ticket`，未移除已寫入的 `PaymentRecord`。 | `ExceptionService.java`、`PaymentRepository.java` | `PaymentRepository` 新增 `remove` 方法，並以雙旗標於異常時移除幽靈交易紀錄與還原票券。 | 已修正 |
| **#09** | 單元測試 (`ReportServiceTest`) | `generateRevenueSummary` 使用一般 `int` 加法與 `Integer::sum`，超過 `Integer.MAX_VALUE` 時靜默溢位。 | `ReportService.java` | 改用 `Math.addExact` 與 `Math.incrementExact` 累加，溢位時立即拋出 `ArithmeticException`。 | 已修正 |
| **#10** | 單元測試設計 (`BillingServiceTest`) | 電動車（`ELECTRIC_CAR`）假日與跨日費率測試案例預期金額人工誤算，導致測試斷言失敗。 | `BillingServiceTest.java` | 依據 `BillingService` 假日日間（35元）／夜間（20元）與上限（420元）規則修正預期值。 | 已修正 |
| **#11** | 整合開發與編譯 (`PaymentService` / 測試) | `PaymentMethod` 列舉常數名稱不一致（實際僅定義 `CASH`、`ELECTRONIC`），造成參考錯誤。 | `PaymentMethod.java`、相關 Service 與測試 | 統一全專案與測試案例使用 `PaymentMethod.CASH` 與 `PaymentMethod.ELECTRONIC`。 | 已修正 |
| **#12** | 單元測試驗證 (`DiscountServiceTest`) | `DiscountService` 部分評估方法存取權限過嚴，無法直接驗證套用之優惠名稱明細。 | `DiscountService.java` | 調整 `resolveAppliedDiscountName` 等方法存取權限為 `public` 並補充測試。 | 已修正 |
| **#13** | PMD 靜態分析 (`mvn pmd:check`) | `ReportService.java` 內出現 2 處 `UselessParentheses` 靜態分析違規警告。 | `ReportService.java` | 移除多餘括號並重新執行 `mvn pmd:check`，達成 0 violations。 | 已修正 |
| **#14** | 網頁介面驗證 (`index.html`) | 前端頁面在 2K 高解析度螢幕下版面容器寬度受限，兩側留白過大且資訊密度不佳。 | `src/main/resources/static/index.html` | 調整 CSS 版面容器最大寬度與響應式格線配置，優化 2K 螢幕顯示比例。 | 已修正 |

#### 已知潛在缺陷與風險（獨立追蹤）

| 編號 | 發現階段／來源 | 潛在風險描述 | 影響範圍 | 建議改善方向 | 狀態 |
| :---: | :--- | :--- | :--- | :--- | :---: |
| **潛在缺陷 1** | 程式碼審查 (`EntryService.enter`) | 已透過 `spotService.allocateSpot` 佔用車位，若後續 `ticketRepository.save(ticket)` 拋出例外，未回滾釋放車位將導致「幽靈佔用」（Spot Leak）。 | `EntryService.java` | 加入 `try-catch` 防護，於存檔失敗時呼叫 `spotService.releaseSpot(spot.getSpotId())` 回滾。 | 待評估／未修正 |
| **潛在缺陷 2** | 程式碼審查 (`EntryService.enter`) | `accessibleSpot = true` 時未限制車種（機車亦可配得身障汽車格），且尚未測試身障車位已滿時應拋出例外或降級配給一般車位。 | `EntryService.java`、`EntryServiceTest.java` | 釐清業務規則後補充車種防呆檢核，並於 `EntryServiceTest` 補齊滿位行為測試。 | 待評估／未修正 |

---

## 7. 團隊資訊、分工與報告影片

### 組別與成員分工

- **組別編號 / 名稱**：`[待填寫]`

| 學號 | 姓名 | 負責模組／工作項目 | 貢獻比例 |
| :--- | :--- | :--- | :---: |
| `[待填寫]` | `[待填寫]` | `[待填寫]` | `[待填寫]`% |
| `[待填寫]` | `[待填寫]` | `[待填寫]` | `[待填寫]`% |
| `[待填寫]` | `[待填寫]` | `[待填寫]` | `[待填寫]`% |
| `[待填寫]` | `[待填寫]` | `[待填寫]` | `[待填寫]`% |

### AI 與工具使用比例說明

- **人工設計與撰寫比例**：`[待填寫]`%（說明需求分析、測試設計策略、手動檢查與除錯部分）
- **AI 輔助開發與測試生成比例**：`[待填寫]`%（說明使用 AI 工具輔助骨架生成、參數化測試擴充、文件整理與人工覆核流程）

### 期末專題報告影片

- **YouTube 簡報與系統展示影片連結**：`[待填寫]`
