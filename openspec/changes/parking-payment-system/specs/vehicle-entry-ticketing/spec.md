# Spec Delta

## Purpose

處理車輛入場時的車牌格式驗證、重複入場檢查與入場票券核發，建立可追蹤的停車憑證生命週期起點。

## ADDED Requirements

### Requirement: License plate format validation
系統 MUST 在車輛入場時驗證車牌格式（非空值、長度與英數字及連字號規則），無效車牌 MUST 被拒絕入場。

#### Scenario: Valid license plate
- **WHEN** 使用者輸入有效車牌（例如 `ABC-1234`）與合法車種
- **THEN** 系統通過車牌格式檢查並繼續入場流程

#### Scenario: Invalid or blank license plate
- **WHEN** 使用者輸入空字串、空白或含非法符號的車牌
- **THEN** 系統拒絕入場並回傳車牌格式錯誤訊息

### Requirement: Duplicate active entry prevention
系統 MUST 檢查車牌是否已有未結案（`PARKED`、`PAID` 或 `OVERSTAY`）的票券，防止同一車輛重複入場。

#### Scenario: Reject duplicate entry
- **WHEN** 某車牌目前仍處於 `PARKED` 狀態時再次嘗試入場
- **THEN** 系統拒絕入場並提示該車輛已在場內

### Requirement: Ticket issuance on entry
系統 MUST 在驗證通過且成功分配車位後核發唯一入場票券，記錄票券編號、車牌、車種、車位編號、入場時間與初始狀態 `PARKED`。

#### Scenario: Issue ticket successfully
- **WHEN** 車輛通過驗證並取得可用車位
- **THEN** 系統回傳狀態為 `PARKED` 且含入場時間戳記的票券
