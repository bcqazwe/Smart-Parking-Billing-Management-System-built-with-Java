# Spec Delta

## Purpose

根據停車時長、車種費率、平假日區分、日間夜間時段、電動車充電費用與跨日每日收費上限，計算精確且可驗證的原始停車費用。

## ADDED Requirements

### Requirement: Entry grace period
系統 MUST 提供入場 15 分鐘（含）內的免費離場寬限期，停車總時長不超過 15 分鐘時停車費為 0 元。

#### Scenario: Exit within 15 minutes
- **WHEN** 車輛於入場後第 15 分鐘（含）內離場
- **THEN** 計算出的停車費為 0 元

#### Scenario: Exit at 16 minutes
- **WHEN** 車輛於入場後第 16 分鐘離場
- **THEN** 系統不再適用免費寬限期，依計費單位開始計費

### Requirement: Billing unit rounding and vehicle rates
超過寬限期後，系統 MUST 以每 30 分鐘為一個計費單位（未滿 30 分鐘以 1 單位計），並依車種（機車、一般汽車、電動車）與平假日套用對應費率。

#### Scenario: Weekday standard car billing
- **WHEN** 一般汽車於平日停車 75 分鐘（超過 15 分鐘寬限期）
- **THEN** 系統依 3 個 30 分鐘單位與平日汽車費率計算費用

#### Scenario: Motorcycle flat or low rate billing
- **WHEN** 機車於平日停車 90 分鐘
- **THEN** 系統套用機車費率並受機車單次/單日上限限制

### Requirement: Day and night rate differentiation with daily cap
系統 MUST 區分日間時段（08:00–22:00）與夜間離峰時段（22:00–08:00）費率，並對每一曆日套用最高收費上限（Daily Cap）；跨日停車須逐日分段計算後加總。

#### Scenario: Reach daily cap on a single day
- **WHEN** 一般汽車於平日連續停車 12 小時，累計金額超過平日上限
- **THEN** 該日停車費鎖定為平日每日最高上限

#### Scenario: Cross-midnight multi-day parking
- **WHEN** 車輛於 23:00 入場並於隔日 10:00 出場
- **THEN** 系統分別計算前一日與隔日費用並各自套用每日上限後加總

### Requirement: Electric vehicle charging fee calculation
系統 MUST 對使用充電樁的電動車依充電度數計算充電費，並於充飽後超過緩衝時間仍佔用時加收佔用費。

#### Scenario: EV charging fee included
- **WHEN** 電動車停車並充電 20 度（未超時佔用）
- **THEN** 總原始費用為停車費加上 20 度對應的充電費
