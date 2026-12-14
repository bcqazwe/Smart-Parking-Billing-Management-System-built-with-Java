package com.parking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.parking.model.Ticket;
import com.parking.model.VehicleType;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * BillingService 單元測試，使用 @ParameterizedTest 覆蓋寬限期、30 分鐘進位、日夜間／平假日費率、跨日上限與充電費。
 */
class BillingServiceTest {
    private BillingService billingService;

    @BeforeEach
    void setUp() {
        billingService = new BillingService();
    }

    @ParameterizedTest
    @CsvSource({
            "CAR, 2026-12-11T09:00, 2026-12-11T09:00, 0",
            "CAR, 2026-12-11T09:00, 2026-12-11T09:14, 0",
            "CAR, 2026-12-11T09:00, 2026-12-11T09:15, 0",
            "CAR, 2026-12-11T09:00, 2026-12-11T09:16, 20",
            "CAR, 2026-12-11T09:00, 2026-12-11T09:30, 20",
            "CAR, 2026-12-11T09:00, 2026-12-11T09:31, 40",
            "CAR, 2026-12-11T09:00, 2026-12-11T10:15, 60",
            "MOTORCYCLE, 2026-12-11T09:00, 2026-12-11T10:30, 30",
            "MOTORCYCLE, 2026-12-11T09:00, 2026-12-11T15:00, 50",
            "CAR, 2026-12-11T09:00, 2026-12-11T21:00, 240",
            "CAR, 2026-12-12T09:00, 2026-12-12T10:00, 60",
            "CAR, 2026-12-12T09:00, 2026-12-12T21:00, 360",
            "CAR, 2026-12-11T22:00, 2026-12-11T23:00, 20",
            "CAR, 2026-12-11T23:00, 2026-12-12T10:00, 380",
            "CAR, 2026-12-11T08:00, 2026-12-12T20:00, 600",
            "ELECTRIC_CAR, 2026-12-11T09:00, 2026-12-11T10:00, 50",
            "ELECTRIC_CAR, 2026-12-12T23:00, 2026-12-13T00:00, 40",
            "ELECTRIC_CAR, 2026-12-12T09:00, 2026-12-12T21:00, 420",
            "MOTORCYCLE, 2026-12-13T22:00, 2026-12-13T23:00, 20"
    })
    void calculateParkingFeeCoversAllTimeBoundariesAndCrossDayCases(
            VehicleType vehicleType, String entryIso, String exitIso, int expectedFee) {
        LocalDateTime entry = LocalDateTime.parse(entryIso);
        LocalDateTime exit = LocalDateTime.parse(exitIso);

        assertEquals(expectedFee, billingService.calculateParkingFee(vehicleType, entry, exit));
    }

    @ParameterizedTest
    @CsvSource({
            "20.0, 0, 200",
            "20.0, 15, 200",
            "20.0, 16, 250",
            "12.5, 46, 225"
    })
    void calculateChargingFeeHandlesKwhAndOvertimeGrace(
            double kwh, int overtimeMinutes, int expectedFee) {
        assertEquals(expectedFee, billingService.calculateChargingFee(kwh, overtimeMinutes));
    }

    @Test
    void calculateTotalFeeIncludesChargingForElectricCarOnly() {
        LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
        LocalDateTime exit = LocalDateTime.of(2026, 12, 11, 10, 0);

        Ticket evTicket = new Ticket("T-EV", "EV-0001", VehicleType.ELECTRIC_CAR, "E-01", entry);
        evTicket.setChargingKwh(20.0);
        assertEquals(250, billingService.calculateTotalFee(evTicket, exit));

        Ticket carTicket = new Ticket("T-CAR", "CAR-0001", VehicleType.CAR, "R-01", entry);
        carTicket.setChargingKwh(20.0);
        assertEquals(40, billingService.calculateTotalFee(carTicket, exit));
    }

    @Test
    void invalidTimeRangeAndNegativeChargingInputsThrow() {
        LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 10, 0);
        LocalDateTime earlierExit = LocalDateTime.of(2026, 12, 11, 9, 59);

        assertThrows(
                IllegalArgumentException.class,
                () -> billingService.calculateParkingFee(VehicleType.CAR, entry, earlierExit));
        assertThrows(
                IllegalArgumentException.class,
                () -> billingService.calculateChargingFee(-1.0, 0));
        assertThrows(
                IllegalArgumentException.class,
                () -> billingService.calculateChargingFee(5.0, -1));
    }

    // 秒數截斷導致「15 分鐘 01 秒」被當成免費
    @Test
    void shouldChargeWhenDurationExceeds15MinutesBySeconds() {
        LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0, 0);
        LocalDateTime exit = LocalDateTime.of(2026, 12, 11, 9, 15, 30); // 已超過 15 分鐘寬限期 30 秒

        // 預期應收 1 個單位 20 元，但實際會回傳 0 元（紅燈！）
        assertEquals(20, billingService.calculateParkingFee(VehicleType.CAR, entry, exit));
    }

    // 非整點入場跨時段（21:45 入場停到 22:15）的費率歸屬誤差
    @Test
    void shouldNotOverchargeFullDayRateWhenHalfIntervalIsInNightTime() {
        // 平日 21:45 入場，22:15 出場（15 分鐘日間、15 分鐘夜間）
        LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 21, 45);
        LocalDateTime exit = LocalDateTime.of(2026, 12, 11, 22, 15);

        // 若按比例或較優惠時段應為 10 元，但目前只看 blockStart 會算出 20 元
        assertEquals(10, billingService.calculateParkingFee(VehicleType.CAR, entry, exit));
    }

    //
    @Test
    void shouldRejectNaNAndInfiniteChargingKwh() {
        assertThrows(
                IllegalArgumentException.class,
                () -> billingService.calculateChargingFee(Double.NaN, 0));
        assertThrows(
                IllegalArgumentException.class,
                () -> billingService.calculateChargingFee(Double.POSITIVE_INFINITY, 0));
    }

    // Ticket 內部狀態未初始化或傳入 null 離場時間時的異常一致性
    @Test
    void shouldRejectNullExitTimeInCalculateTotalFee() {
        Ticket ticket = new Ticket("T-01", "ABC-1234", VehicleType.CAR, "R-01",
                LocalDateTime.of(2026, 12, 11, 9, 0));
        assertThrows(
                NullPointerException.class,
                () -> billingService.calculateTotalFee(ticket, null));
    }

    @Test
    void calculateParkingFeeRoundsUpSubSecondDurationPastBillingUnit() {
        LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0, 0, 0);
        LocalDateTime exit = LocalDateTime.of(2026, 12, 11, 9, 30, 0, 1);

        assertEquals(40, billingService.calculateParkingFee(VehicleType.CAR, entry, exit));
    }
}
