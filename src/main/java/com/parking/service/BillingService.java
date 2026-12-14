package com.parking.service;

import com.parking.model.Ticket;
import com.parking.model.VehicleType;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 動態計費引擎，負責寬限期、30 分鐘進位、車種與平假日／日夜間費率、跨日每日上限及電動車充電費計算。
 */
public class BillingService {
    public static final int ENTRY_GRACE_MINUTES = 15;
    public static final int BILLING_UNIT_MINUTES = 30;
    public static final LocalTime DAY_START = LocalTime.of(8, 0);
    public static final LocalTime NIGHT_START = LocalTime.of(22, 0);

    public static final int CHARGING_RATE_PER_KWH = 10;
    public static final int CHARGING_OVERTIME_GRACE_MINUTES = 15;
    public static final int CHARGING_OVERTIME_RATE_PER_UNIT = 50;

    private static final int CAR_WEEKDAY_DAY_RATE = 20;
    private static final int CAR_WEEKDAY_NIGHT_RATE = 10;
    private static final int CAR_WEEKEND_DAY_RATE = 30;
    private static final int CAR_WEEKEND_NIGHT_RATE = 15;
    private static final int CAR_WEEKDAY_CAP = 240;
    private static final int CAR_WEEKEND_CAP = 360;

    private static final int EV_WEEKDAY_DAY_RATE = 25;
    private static final int EV_WEEKDAY_NIGHT_RATE = 15;
    private static final int EV_WEEKEND_DAY_RATE = 35;
    private static final int EV_WEEKEND_NIGHT_RATE = 20;
    private static final int EV_WEEKDAY_CAP = 300;
    private static final int EV_WEEKEND_CAP = 420;

    private static final int MOTO_WEEKDAY_DAY_RATE = 10;
    private static final int MOTO_WEEKDAY_NIGHT_RATE = 5;
    private static final int MOTO_WEEKEND_DAY_RATE = 15;
    private static final int MOTO_WEEKEND_NIGHT_RATE = 10;
    private static final int MOTO_WEEKDAY_CAP = 50;
    private static final int MOTO_WEEKEND_CAP = 80;

    /**
     * 計算票券於指定離場時間的原始總費用（含停車費與電動車充電費）。
     */
    public int calculateTotalFee(Ticket ticket, LocalDateTime exitTime) {
        Objects.requireNonNull(ticket, "ticket must not be null");
        int parkingFee =
                calculateParkingFee(ticket.getVehicleType(), ticket.getEntryTime(), exitTime);
        int chargingFee = 0;
        if (ticket.getVehicleType() == VehicleType.ELECTRIC_CAR) {
            chargingFee =
                    calculateChargingFee(
                            ticket.getChargingKwh(), ticket.getChargingOvertimeMinutes());
        }
        return parkingFee + chargingFee;
    }

    /**
     * 依車種、入場時間與離場時間計算純停車費用（含寬限期、日夜間與平假日費率、跨日每日上限）。
     */
    public int calculateParkingFee(
            VehicleType vehicleType, LocalDateTime entryTime, LocalDateTime exitTime) {
        Objects.requireNonNull(vehicleType, "vehicleType must not be null");
        Objects.requireNonNull(entryTime, "entryTime must not be null");
        Objects.requireNonNull(exitTime, "exitTime must not be null");

        if (exitTime.isBefore(entryTime)) {
            throw new IllegalArgumentException("Exit time cannot be before entry time");
        }

        Duration duration = Duration.between(entryTime, exitTime);
        if (duration.compareTo(Duration.ofMinutes(ENTRY_GRACE_MINUTES)) <= 0) {
            return 0;
        }

        Map<LocalDate, Integer> dailyCharges = new LinkedHashMap<>();
        long totalSeconds = duration.getSeconds() + (duration.getNano() > 0 ? 1 : 0);
        long unitSeconds = BILLING_UNIT_MINUTES * 60L;
        long totalUnits = (totalSeconds + unitSeconds - 1) / unitSeconds;
        for (long unitIndex = 0; unitIndex < totalUnits; unitIndex++) {
            LocalDateTime blockStart = entryTime.plusMinutes(unitIndex * BILLING_UNIT_MINUTES);
            LocalDateTime rawBlockEnd = blockStart.plusMinutes(BILLING_UNIT_MINUTES);
            LocalDateTime blockEnd = rawBlockEnd.isAfter(exitTime) ? exitTime : rawBlockEnd;
            LocalDate date = blockStart.toLocalDate();
            int unitRate = getLowestUnitRateInInterval(vehicleType, blockStart, blockEnd);
            int current = dailyCharges.getOrDefault(date, 0);
            int cap = getDailyCap(vehicleType, isWeekend(date));
            dailyCharges.put(date, Math.min(cap, current + unitRate));
        }

        int totalFee = 0;
        for (int dailyFee : dailyCharges.values()) {
            totalFee += dailyFee;
        }
        return totalFee;
    }

    /**
     * 計算電動車充電費與充飽後超時佔用費。
     */
    public int calculateChargingFee(double kwh, int overtimeMinutes) {
        if (!Double.isFinite(kwh) || kwh < 0) {
            throw new IllegalArgumentException("Charging kWh must be a finite non-negative number");
        }
        if (overtimeMinutes < 0) {
            throw new IllegalArgumentException("Charging overtime minutes must not be negative");
        }
        int energyFee = (int) Math.round(kwh * CHARGING_RATE_PER_KWH);
        int overtimeFee = 0;
        if (overtimeMinutes > CHARGING_OVERTIME_GRACE_MINUTES) {
            int billableOvertime = overtimeMinutes - CHARGING_OVERTIME_GRACE_MINUTES;
            int overtimeUnits =
                    (billableOvertime + BILLING_UNIT_MINUTES - 1) / BILLING_UNIT_MINUTES;
            overtimeFee = overtimeUnits * CHARGING_OVERTIME_RATE_PER_UNIT;
        }
        return energyFee + overtimeFee;
    }

    /**
     * 取得指定車種於平假日與日夜間時段的單一計費單位（30 分鐘）費率。
     */
    public int getUnitRate(VehicleType vehicleType, LocalDateTime timestamp) {
        boolean weekend = isWeekend(timestamp.toLocalDate());
        boolean daytime = isDaytime(timestamp.toLocalTime());
        return switch (vehicleType) {
            case CAR -> selectRate(
                    weekend,
                    daytime,
                    CAR_WEEKDAY_DAY_RATE,
                    CAR_WEEKDAY_NIGHT_RATE,
                    CAR_WEEKEND_DAY_RATE,
                    CAR_WEEKEND_NIGHT_RATE);
            case ELECTRIC_CAR -> selectRate(
                    weekend,
                    daytime,
                    EV_WEEKDAY_DAY_RATE,
                    EV_WEEKDAY_NIGHT_RATE,
                    EV_WEEKEND_DAY_RATE,
                    EV_WEEKEND_NIGHT_RATE);
            case MOTORCYCLE -> selectRate(
                    weekend,
                    daytime,
                    MOTO_WEEKDAY_DAY_RATE,
                    MOTO_WEEKDAY_NIGHT_RATE,
                    MOTO_WEEKEND_DAY_RATE,
                    MOTO_WEEKEND_NIGHT_RATE);
        };
    }

    /**
     * 取得指定車種於平日或假日的單日最高收費上限。
     */
    public int getDailyCap(VehicleType vehicleType, boolean weekend) {
        return switch (vehicleType) {
            case CAR -> weekend ? CAR_WEEKEND_CAP : CAR_WEEKDAY_CAP;
            case ELECTRIC_CAR -> weekend ? EV_WEEKEND_CAP : EV_WEEKDAY_CAP;
            case MOTORCYCLE -> weekend ? MOTO_WEEKEND_CAP : MOTO_WEEKDAY_CAP;
        };
    }

    public boolean isWeekend(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY;
    }

    public boolean isDaytime(LocalTime time) {
        return !time.isBefore(DAY_START) && time.isBefore(NIGHT_START);
    }

    private int getLowestUnitRateInInterval(
            VehicleType vehicleType, LocalDateTime blockStart, LocalDateTime blockEnd) {
        int startRate = getUnitRate(vehicleType, blockStart);
        if (!blockEnd.isAfter(blockStart)) {
            return startRate;
        }
        int endRate = getUnitRate(vehicleType, blockEnd.minusNanos(1));
        return Math.min(startRate, endRate);
    }

    private int selectRate(
            boolean weekend,
            boolean daytime,
            int weekdayDay,
            int weekdayNight,
            int weekendDay,
            int weekendNight) {
        if (weekend) {
            return daytime ? weekendDay : weekendNight;
        }
        return daytime ? weekdayDay : weekdayNight;
    }
}
