package com.parking.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 繳費交易紀錄領域模型，供帳務追蹤與營收報表統計使用。
 */
public class PaymentRecord {
    private final String paymentId;
    private final String ticketId;
    private final String licensePlate;
    private final VehicleType vehicleType;
    private final PaymentMethod paymentMethod;
    private final int amountDue;
    private final int amountPaid;
    private final int changeAmount;
    private final int penaltyAmount;
    private final LocalDateTime paymentTime;

    public PaymentRecord(
            String paymentId,
            String ticketId,
            String licensePlate,
            VehicleType vehicleType,
            PaymentMethod paymentMethod,
            int amountDue,
            int amountPaid,
            int changeAmount,
            int penaltyAmount,
            LocalDateTime paymentTime) {
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId must not be null");
        this.ticketId = Objects.requireNonNull(ticketId, "ticketId must not be null");
        this.licensePlate = Objects.requireNonNull(licensePlate, "licensePlate must not be null");
        this.vehicleType = Objects.requireNonNull(vehicleType, "vehicleType must not be null");
        this.paymentMethod = Objects.requireNonNull(paymentMethod, "paymentMethod must not be null");
        this.amountDue = amountDue;
        this.amountPaid = amountPaid;
        this.changeAmount = changeAmount;
        this.penaltyAmount = penaltyAmount;
        this.paymentTime = Objects.requireNonNull(paymentTime, "paymentTime must not be null");
    }

    public String getPaymentId() {
        return paymentId;
    }

    public String getTicketId() {
        return ticketId;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public int getAmountDue() {
        return amountDue;
    }

    public int getAmountPaid() {
        return amountPaid;
    }

    public int getChangeAmount() {
        return changeAmount;
    }

    public int getPenaltyAmount() {
        return penaltyAmount;
    }

    public LocalDateTime getPaymentTime() {
        return paymentTime;
    }
}
