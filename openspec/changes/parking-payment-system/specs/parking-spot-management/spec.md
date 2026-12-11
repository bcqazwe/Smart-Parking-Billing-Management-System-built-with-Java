# Spec Delta

## Purpose

管理停車場內各類車位（一般汽車、機車、身障優先、電動車充電位）的配置、即時剩餘數量查詢與車位狀態切換，確保車輛入場與離場時車位資源正確分配與釋放。

## ADDED Requirements

### Requirement: Spot allocation by vehicle type
系統 MUST 依入場車輛類型分配對應的可用車位，並在分配成功後將該車位狀態標記為佔用。

#### Scenario: Successful spot allocation
- **WHEN** 一輛一般汽車入場且一般汽車車位有空位
- **THEN** 系統分配一個空閒車位並將可用車位數減 1

#### Scenario: No available spot for vehicle type
- **WHEN** 一輛電動車入場但電動車充電位已滿
- **THEN** 系統拒絕入場並回傳車位已滿錯誤

### Requirement: Spot release on exit
系統 MUST 在車輛完成離場時將對應車位狀態恢復為空閒，且可用車位數不得超過該區總車位數。

#### Scenario: Normal spot release
- **WHEN** 佔用中的車位執行離場釋放
- **THEN** 該車位狀態變為空閒且可用車位數加 1

#### Scenario: Release an already available spot
- **WHEN** 嘗試釋放一個已經是空閒狀態的車位
- **THEN** 系統拒絕操作並維持原有車位數量不變

### Requirement: Spot maintenance mode toggle
系統 MUST 支援管理員將空閒車位設為維護中或解除維護，且維護中的車位不得被分配給入場車輛。

#### Scenario: Set available spot to maintenance
- **WHEN** 管理員將空閒車位標記為維護中
- **THEN** 該車位狀態變為維護中且可用車位數減 1

#### Scenario: Cannot set occupied spot to maintenance
- **WHEN** 管理員嘗試將佔用中的車位標記為維護中
- **THEN** 系統拒絕操作並維持佔用狀態
