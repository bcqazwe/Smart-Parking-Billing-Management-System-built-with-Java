package com.parking.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 停車票券領域模型，追蹤車輛入場至離場的完整狀態與計費資訊。
 */
public class Ticket {
    private final String ticketId;
    private final String licensePlate;
    private final VehicleType vehicleType;
    private final String spotId;
    private final LocalDateTime entryTime;
    private TicketStatus status;
    private LocalDateTime paidTime;
    private LocalDateTime overstayTime;
    private LocalDateTime exitTime;
    private int paidAmount;
    private double chargingKwh;
    private int chargingOvertimeMinutes;

    public Ticket(
            String ticketId,
            String licensePlate,
            VehicleType vehicleType,
            String spotId,
            LocalDateTime entryTime) {
        this.ticketId = Objects.requireNonNull(ticketId, "ticketId must not be null");
        this.licensePlate = Objects.requireNonNull(licensePlate, "licensePlate must not be null");
        this.vehicleType = Objects.requireNonNull(vehicleType, "vehicleType must not be null");
        this.spotId = Objects.requireNonNull(spotId, "spotId must not be null");
        this.entryTime = Objects.requireNonNull(entryTime, "entryTime must not be null");
        this.status = TicketStatus.PARKED;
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

    public String getSpotId() {
        return spotId;
    }

    public LocalDateTime getEntryTime() {
        return entryTime;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public void setStatus(TicketStatus status) {
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public LocalDateTime getPaidTime() {
        return paidTime;
    }

    public void setPaidTime(LocalDateTime paidTime) {
        this.paidTime = paidTime;
    }

    public LocalDateTime getOverstayTime() {
        return overstayTime;
    }

    public void setOverstayTime(LocalDateTime overstayTime) {
        this.overstayTime = overstayTime;
    }

    public LocalDateTime getExitTime() {
        return exitTime;
    }

    public void setExitTime(LocalDateTime exitTime) {
        this.exitTime = exitTime;
    }

    public int getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(int paidAmount) {
        this.paidAmount = paidAmount;
    }

    public double getChargingKwh() {
        return chargingKwh;
    }

    public void setChargingKwh(double chargingKwh) {
        this.chargingKwh = chargingKwh;
    }

    public int getChargingOvertimeMinutes() {
        return chargingOvertimeMinutes;
    }

    public void setChargingOvertimeMinutes(int chargingOvertimeMinutes) {
        this.chargingOvertimeMinutes = chargingOvertimeMinutes;
    }
}
