package com.parking.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * 月租會員領域模型，記錄會員車牌與有效期間。
 */
public class Membership {
    private final String memberId;
    private final String licensePlate;
    private final LocalDate startDate;
    private final LocalDate expiryDate;

    public Membership(String memberId, String licensePlate, LocalDate startDate, LocalDate expiryDate) {
        this.memberId = Objects.requireNonNull(memberId, "memberId must not be null");
        this.licensePlate = Objects.requireNonNull(licensePlate, "licensePlate must not be null");
        this.startDate = Objects.requireNonNull(startDate, "startDate must not be null");
        this.expiryDate = Objects.requireNonNull(expiryDate, "expiryDate must not be null");
        if (expiryDate.isBefore(startDate)) {
            throw new IllegalArgumentException("expiryDate must not be before startDate");
        }
    }

    public String getMemberId() {
        return memberId;
    }

    public String getLicensePlate() {
        return licensePlate;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    /**
     * 判斷會員資格於指定日期（含起始與到期日）是否有效。
     */
    public boolean isActiveOn(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return !date.isBefore(startDate) && !date.isAfter(expiryDate);
    }
}
