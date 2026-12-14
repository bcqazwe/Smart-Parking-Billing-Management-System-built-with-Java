package com.parking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.parking.model.ParkingSpot;
import com.parking.model.PaymentMethod;
import com.parking.model.PaymentRecord;
import com.parking.model.SpotType;
import com.parking.model.VehicleType;
import com.parking.repository.PaymentRepository;
import com.parking.repository.SpotRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * ReportService 單元測試，驗證日期區間／車種／支付方式營收彙總與車位使用率（含除以零防護）。
 */
class ReportServiceTest {
    private PaymentRepository paymentRepository;
    private SpotService spotService;
    private ReportService reportService;

    @BeforeEach
    void setUp() {
        paymentRepository = new PaymentRepository();
        spotService = new SpotService(new SpotRepository());
        reportService = new ReportService(paymentRepository, spotService);
    }

    @Test
    void generateRevenueSummaryAggregatesByDateRangeVehicleTypeAndPaymentMethod() {
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-1",
                        "T-1",
                        "CAR-0001",
                        VehicleType.CAR,
                        PaymentMethod.CASH,
                        60,
                        100,
                        40,
                        0,
                        LocalDateTime.of(2026, 12, 10, 10, 0)));
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-2",
                        "T-2",
                        "EV-0001",
                        VehicleType.ELECTRIC_CAR,
                        PaymentMethod.ELECTRONIC,
                        250,
                        250,
                        0,
                        0,
                        LocalDateTime.of(2026, 12, 11, 12, 0)));
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-3",
                        "T-3",
                        "MOTO-01",
                        VehicleType.MOTORCYCLE,
                        PaymentMethod.CASH,
                        30,
                        50,
                        20,
                        0,
                        LocalDateTime.of(2026, 12, 11, 18, 0)));
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-4",
                        "T-4",
                        "CAR-0002",
                        VehicleType.CAR,
                        PaymentMethod.ELECTRONIC,
                        540,
                        540,
                        0,
                        500,
                        LocalDateTime.of(2026, 12, 12, 9, 0)));

        ReportService.RevenueSummary summary = reportService.generateRevenueSummary(
                LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 12));

        assertEquals(820, summary.totalRevenue());
        assertEquals(3, summary.totalTransactions());
        assertEquals(540, summary.revenueByVehicleType().get(VehicleType.CAR));
        assertEquals(250, summary.revenueByVehicleType().get(VehicleType.ELECTRIC_CAR));
        assertEquals(30, summary.revenueByVehicleType().get(VehicleType.MOTORCYCLE));
        assertEquals(30, summary.revenueByPaymentMethod().get(PaymentMethod.CASH));
        assertEquals(790, summary.revenueByPaymentMethod().get(PaymentMethod.ELECTRONIC));
    }

    @Test
    void generateRevenueSummaryReturnsZeroWhenNoTransactionsMatch() {
        ReportService.RevenueSummary emptySummary = reportService.generateRevenueSummary(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 5));

        assertEquals(0, emptySummary.totalRevenue());
        assertEquals(0, emptySummary.totalTransactions());
        assertEquals(0, emptySummary.revenueByVehicleType().get(VehicleType.CAR));
        assertEquals(0, emptySummary.revenueByPaymentMethod().get(PaymentMethod.CASH));
    }

    @Test
    void generateRevenueSummaryRejectsInvalidDateRange() {
        assertThrows(
                IllegalArgumentException.class,
                () -> reportService.generateRevenueSummary(
                        LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 10)));
    }

    @Test
    void calculateOccupancyRateHandlesNormalAndZeroTotalSpotsSafely() {
        for (int i = 1; i <= 10; i++) {
            spotService.registerSpot(new ParkingSpot("R-" + i, SpotType.REGULAR));
        }
        for (int i = 1; i <= 4; i++) {
            spotService.allocateSpot(SpotType.REGULAR);
        }

        spotService.registerSpot(new ParkingSpot("E-1", SpotType.EV_CHARGING));
        spotService.setMaintenance("E-1", true);

        assertEquals(40.0, reportService.calculateOccupancyRate(SpotType.REGULAR), 0.001);
        assertEquals(0.0, reportService.calculateOccupancyRate(SpotType.EV_CHARGING), 0.001);
        assertEquals(0.0, reportService.calculateOccupancyRate(SpotType.MOTORCYCLE), 0.001);

        Map<SpotType, Double> allRates = reportService.calculateAllOccupancyRates();
        assertEquals(40.0, allRates.get(SpotType.REGULAR), 0.001);
        assertEquals(0.0, allRates.get(SpotType.EV_CHARGING), 0.001);
        assertEquals(40.0, reportService.calculateOverallOccupancyRate(), 0.001);
    }

    @Test
    void calculateOverallOccupancyRateReturnsZeroWhenNoNonMaintenanceSpotsExist() {
        assertEquals(0.0, reportService.calculateOverallOccupancyRate(), 0.001);
    }

    @Test
    void generateRevenueSummaryShouldNotOverflowOnLargeAmounts() {
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-OVF-1",
                        "T-1",
                        "CAR-0001",
                        VehicleType.CAR,
                        PaymentMethod.CASH,
                        Integer.MAX_VALUE,
                        Integer.MAX_VALUE,
                        0,
                        0,
                        LocalDateTime.of(2026, 12, 11, 10, 0)));
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-OVF-2",
                        "T-2",
                        "CAR-0002",
                        VehicleType.CAR,
                        PaymentMethod.CASH,
                        100,
                        100,
                        0,
                        0,
                        LocalDateTime.of(2026, 12, 11, 11, 0)));

        // 預期：不該靜默溢位變成負數（應拋出 ArithmeticException，或改用 long 儲存）
        assertThrows(
                ArithmeticException.class,
                () -> reportService.generateRevenueSummary(
                        LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 11)));
    }

    @Test
    void generateRevenueSummaryIncludesExactStartAndEndDateBoundaries() {
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-BEFORE",
                        "T-0",
                        "CAR-0000",
                        VehicleType.CAR,
                        PaymentMethod.CASH,
                        100,
                        100,
                        0,
                        0,
                        LocalDateTime.of(2026, 12, 10, 23, 59, 59)));
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-START",
                        "T-1",
                        "CAR-0001",
                        VehicleType.CAR,
                        PaymentMethod.CASH,
                        200,
                        200,
                        0,
                        0,
                        LocalDateTime.of(2026, 12, 11, 0, 0, 0)));
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-END",
                        "T-2",
                        "CAR-0002",
                        VehicleType.CAR,
                        PaymentMethod.CASH,
                        300,
                        300,
                        0,
                        0,
                        LocalDateTime.of(2026, 12, 11, 23, 59, 59)));
        paymentRepository.save(
                new PaymentRecord(
                        "PAY-AFTER",
                        "T-3",
                        "CAR-0003",
                        VehicleType.CAR,
                        PaymentMethod.CASH,
                        400,
                        400,
                        0,
                        0,
                        LocalDateTime.of(2026, 12, 12, 0, 0, 0)));

        ReportService.RevenueSummary summary = reportService.generateRevenueSummary(
                LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 11));

        assertEquals(500, summary.totalRevenue());
        assertEquals(2, summary.totalTransactions());
    }

    @Test
    void returnedMapsFromReportServiceShouldBeUnmodifiable() {
        ReportService.RevenueSummary summary = reportService.generateRevenueSummary(
                LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 11));
        Map<SpotType, Double> rates = reportService.calculateAllOccupancyRates();

        assertThrows(
                UnsupportedOperationException.class,
                () -> summary.revenueByVehicleType().put(VehicleType.CAR, 9999));
        assertThrows(
                UnsupportedOperationException.class,
                () -> summary.revenueByPaymentMethod().put(PaymentMethod.CASH, 9999));
        assertThrows(
                UnsupportedOperationException.class,
                () -> rates.put(SpotType.REGULAR, 100.0));
    }
}
