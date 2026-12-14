package com.parking.service;

import com.parking.model.PaymentMethod;
import com.parking.model.PaymentRecord;
import com.parking.model.SpotType;
import com.parking.model.VehicleType;
import com.parking.repository.PaymentRepository;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * 營收與車位使用率報表服務，支援依日期區間、車種與支付方式統計營收，並提供除以零防護之使用率計算。
 */
public class ReportService {
    private final PaymentRepository paymentRepository;
    private final SpotService spotService;

    public ReportService(PaymentRepository paymentRepository, SpotService spotService) {
        this.paymentRepository =
                Objects.requireNonNull(paymentRepository, "paymentRepository must not be null");
        this.spotService = Objects.requireNonNull(spotService, "spotService must not be null");
    }

    /**
     * 依起訖日期（含當日）彙總總營收、交易筆數、各車種與各支付方式營收明細。
     */
    public RevenueSummary generateRevenueSummary(LocalDate startDate, LocalDate endDate) {
        Objects.requireNonNull(startDate, "startDate must not be null");
        Objects.requireNonNull(endDate, "endDate must not be null");
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate must not be after endDate");
        }

        int totalRevenue = 0;
        int totalTransactions = 0;
        Map<VehicleType, Integer> byVehicleType = initializeEnumMap(VehicleType.class);
        Map<PaymentMethod, Integer> byPaymentMethod = initializeEnumMap(PaymentMethod.class);

        for (PaymentRecord record : paymentRepository.findAll()) {
            LocalDate paymentDate = record.getPaymentTime().toLocalDate();
            if (!paymentDate.isBefore(startDate) && !paymentDate.isAfter(endDate)) {
                int amount = record.getAmountDue();
                totalRevenue = Math.addExact(totalRevenue, amount);
                totalTransactions = Math.incrementExact(totalTransactions);
                byVehicleType.merge(record.getVehicleType(), amount, Math::addExact);
                byPaymentMethod.merge(record.getPaymentMethod(), amount, Math::addExact);
            }
        }

        return new RevenueSummary(
                totalRevenue,
                totalTransactions,
                Collections.unmodifiableMap(byVehicleType),
                Collections.unmodifiableMap(byPaymentMethod));
    }

    /**
     * 計算指定車位類型的即時使用率百分比（0.0–100.0）；當可用總數為 0 時安全回傳 0.0。
     */
    public double calculateOccupancyRate(SpotType spotType) {
        Objects.requireNonNull(spotType, "spotType must not be null");
        int totalNonMaintenance = spotService.getTotalNonMaintenanceCount(spotType);
        if (totalNonMaintenance == 0) {
            return 0.0;
        }
        int occupied = spotService.getOccupiedCount(spotType);
        return (occupied * 100.0) / totalNonMaintenance;
    }

    /**
     * 計算所有車位類型的即時使用率百分比明細。
     */
    public Map<SpotType, Double> calculateAllOccupancyRates() {
        Map<SpotType, Double> rates = new EnumMap<>(SpotType.class);
        for (SpotType spotType : SpotType.values()) {
            rates.put(spotType, calculateOccupancyRate(spotType));
        }
        return Collections.unmodifiableMap(rates);
    }

    /**
     * 計算全場整體車位使用率百分比（0.0–100.0）；當全場可用總數為 0 時安全回傳 0.0。
     */
    public double calculateOverallOccupancyRate() {
        int totalOccupied = 0;
        int totalNonMaintenance = 0;
        for (SpotType spotType : SpotType.values()) {
            totalOccupied += spotService.getOccupiedCount(spotType);
            totalNonMaintenance += spotService.getTotalNonMaintenanceCount(spotType);
        }
        if (totalNonMaintenance == 0) {
            return 0.0;
        }
        return (totalOccupied * 100.0) / totalNonMaintenance;
    }

    private <E extends Enum<E>> Map<E, Integer> initializeEnumMap(Class<E> enumClass) {
        Map<E, Integer> map = new EnumMap<>(enumClass);
        for (E constant : enumClass.getEnumConstants()) {
            map.put(constant, 0);
        }
        return map;
    }

    /**
     * 營收報表彙總結果。
     */
    public record RevenueSummary(
            int totalRevenue,
            int totalTransactions,
            Map<VehicleType, Integer> revenueByVehicleType,
            Map<PaymentMethod, Integer> revenueByPaymentMethod) {}
}
