# Spec Delta

## Purpose

管理月租會員資格、商場消費折抵券、身障與早鳥優惠之折抵計算，並規範多種優惠同時存在時的互斥與最低金額為零原則。

## ADDED Requirements

### Requirement: Monthly member validation
系統 MUST 驗證車牌是否為有效月租會員（結帳日期小於或等於會員到期日），有效會員停車費免收（電動車充電費另計）。

#### Scenario: Active monthly member on expiry date
- **WHEN** 月租會員於到期日當天（含）結帳出場
- **THEN** 系統判定會員有效，停車費折抵為 0 元

#### Scenario: Expired monthly member
- **WHEN** 月租會員於到期日隔天結帳出場
- **THEN** 系統判定會員已過期，改依一般臨停費率計費

### Requirement: Shopping receipt hour deduction
系統 MUST 支援依消費金額折抵停車時數（例如滿額折抵 1 至 3 小時），折抵後應付金額最低為 0 元，不得為負數。

#### Scenario: Deduction exceeds parking fee
- **WHEN** 車輛停車費用為 60 元且套用折抵 2 小時（價值超過 60 元）
- **THEN** 折抵後應付金額為 0 元而非負數

### Requirement: Discount mutual exclusion rule
系統 MUST 強制執行優惠互斥規則：身障優惠與早鳥優惠不可與商場消費折抵同時疊加使用；若同時符合多項互斥優惠，系統應選擇對車主最優惠（應付金額最低）者套用。

#### Scenario: Mutually exclusive discounts choose best rate
- **WHEN** 車主同時擁有身障半價優惠與商場 2 小時折抵券
- **THEN** 系統分別試算兩種折抵結果並套用應付金額較低者，不重複折抵
