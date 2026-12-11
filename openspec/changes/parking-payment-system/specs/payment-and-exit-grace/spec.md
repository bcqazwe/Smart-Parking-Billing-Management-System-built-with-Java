# Spec Delta

## Purpose

處理車輛結帳付款（現金找零、電子支付與失敗處理）、繳費後 15 分鐘離場緩衝期判定，以及緩衝超時補繳差額的票券狀態轉換。

## ADDED Requirements

### Requirement: Payment execution and change calculation
系統 MUST 支援現金與電子支付結帳；現金付款金額不足時 MUST 拒絕結帳，付款金額大於應付金額時 MUST 正確計算找零並將票券狀態轉為 `PAID`。

#### Scenario: Cash payment with change
- **WHEN** 應付金額為 90 元，車主以現金支付 100 元
- **THEN** 系統完成結帳、回傳找零 10 元，並將票券狀態設為 `PAID`

#### Scenario: Insufficient cash payment
- **WHEN** 應付金額為 90 元，車主支付 50 元
- **THEN** 系統拒絕結帳、維持原票券狀態並回傳金額不足錯誤

#### Scenario: Electronic payment failure
- **WHEN** 電子支付閘道回傳餘額不足或授權失敗
- **THEN** 系統維持未繳費狀態並允許車主改用其他方式付款

### Requirement: Post-payment exit grace period
系統 MUST 在繳費成功後給予 15 分鐘（含）離場緩衝期；緩衝期內離場時票券轉為 `EXITED` 並釋放車位，超過 15 分鐘則轉為 `OVERSTAY` 並需補繳超時差額。

#### Scenario: Exit within post-payment grace period
- **WHEN** 票券狀態為 `PAID` 且車主於繳費後第 15 分鐘（含）到達出口
- **THEN** 系統放行離場、將票券狀態更新為 `EXITED` 並釋放車位

#### Scenario: Overstay after payment
- **WHEN** 票券狀態為 `PAID` 但車主於繳費後第 16 分鐘才到達出口
- **THEN** 系統將票券狀態轉為 `OVERSTAY` 並計算超時需補繳的差額費用

#### Scenario: Overstay supplementary payment and exit
- **WHEN** 狀態為 `OVERSTAY` 的票券完成補繳差額
- **THEN** 系統將票券重新設為 `PAID` 並重新給予 15 分鐘離場緩衝期
