package com.parking.service;

/**
 * 電子支付閘道介面，供模擬授權成功、餘額不足或授權失敗等情境。
 */
@FunctionalInterface
public interface ElectronicPaymentGateway {
    /**
     * 向指定票券執行電子扣款。
     *
     * @param ticketId 票券編號
     * @param amount 應扣款金額
     * @return 扣款成功回傳 {@code true}，失敗回傳 {@code false}
     */
    boolean charge(String ticketId, int amount);
}
