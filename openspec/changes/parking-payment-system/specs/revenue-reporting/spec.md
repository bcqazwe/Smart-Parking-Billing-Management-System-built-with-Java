# Spec Delta

## Purpose

提供依日期區間、車種與支付方式彙總停車場營收與車位使用率的統計報表功能，支援營運稽核與資料查詢。

## ADDED Requirements

### Requirement: Revenue summary by date range and dimensions
系統 MUST 支援查詢指定日期區間內的總營收、總交易筆數，並可依車種與支付方式分類加總。

#### Scenario: Query revenue for valid date range
- **WHEN** 管理員查詢某日（含起訖日）的營收報表且當日有多筆已結帳紀錄
- **THEN** 系統回傳正確的總金額、筆數及各車種／支付方式明細

#### Scenario: Query revenue with no transactions
- **WHEN** 管理員查詢沒有任何交易紀錄的日期區間
- **THEN** 系統回傳總金額 0 元與交易筆數 0

#### Scenario: Invalid report date range
- **WHEN** 查詢的起始日期晚於結束日期
- **THEN** 系統拒絕查詢並回傳日期區間錯誤訊息

### Requirement: Occupancy rate calculation
系統 MUST 能依各車位類型計算即時使用率（佔用車位數 / 非維護中總車位數），當可用車位總數為 0 時 MUST 安全回傳 0% 而不得發生除以零例外。

#### Scenario: Normal occupancy rate calculation
- **WHEN** 一般汽車區共 10 個可用車位且目前佔用 4 個
- **THEN** 系統回傳一般汽車區使用率為 40.0%

#### Scenario: Zero total spots safety
- **WHEN** 某區所有車位皆為維護中（可用總數為 0）
- **THEN** 系統安全回傳使用率 0.0%
