# Spec Delta

## Purpose

處理停車場營運中的異常情境，包含票券遺失補登與罰金計算、黑名單與欠費車輛入場攔截，以及無效時間區間防呆。

## ADDED Requirements

### Requirement: Lost ticket penalty and settlement
當車主遺失票券時，系統 MUST 允許透過車牌查詢場內 `PARKED` 票券，標記為 `LOST` 並加收固定遺失罰金加上實際停車費（或最高當日費率），結清後才可放行並釋放車位。

#### Scenario: Settle lost ticket
- **WHEN** 場內車輛申報遺失票券並完成罰金與停車費繳納
- **THEN** 系統將票券結案為 `EXITED`、記錄罰金明細並釋放該車位

### Requirement: Blacklist and unpaid balance interception
系統 MUST 維護欠費與黑名單車輛清單，黑名單車輛於嘗試入場時 MUST 被拒絕。

#### Scenario: Blacklisted vehicle attempts entry
- **WHEN** 位於黑名單中的車牌嘗試入場
- **THEN** 系統拒絕核發票券並顯示需先結清欠費的提示

### Requirement: Invalid time range protection
系統 MUST 驗證出場時間或結帳時間不得早於入場時間，否則拒絕計費並拋出無效時間區間例外。

#### Scenario: Exit time earlier than entry time
- **WHEN** 傳入的結帳時間早於票券的入場時間
- **THEN** 系統拒絕計算費用並拋出時間順序錯誤例外
