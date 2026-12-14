package com.parking.service;

import com.parking.repository.MemberRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Locale;
import java.util.Objects;

/**
 * 優惠與會員折抵服務，負責月租會員效期判定、消費折抵券最低 0 元保護，以及身障／早鳥與消費折抵互斥擇優。
 */
public class DiscountService {
    public static final LocalTime EARLY_BIRD_CUTOFF = LocalTime.of(8, 0);
    public static final int DISABLED_DISCOUNT_PERCENT = 50;
    public static final int EARLY_BIRD_DISCOUNT_PERCENT = 20;

    public static final int RECEIPT_TIER_1_AMOUNT = 500;
    public static final int RECEIPT_TIER_2_AMOUNT = 1000;
    public static final int RECEIPT_TIER_3_AMOUNT = 2000;

    private final MemberRepository memberRepository;

    public DiscountService(MemberRepository memberRepository) {
        this.memberRepository =
                Objects.requireNonNull(memberRepository, "memberRepository must not be null");
    }

    /**
     * 依結帳日期判定指定車牌是否為有效月租會員（到期日當天含有效）。
     */
    public boolean isActiveMember(String licensePlate, LocalDate checkoutDate) {
        Objects.requireNonNull(licensePlate, "licensePlate must not be null");
        Objects.requireNonNull(checkoutDate, "checkoutDate must not be null");
        String normalizedPlate = normalizeLicensePlate(licensePlate);
        if (normalizedPlate.isEmpty()) {
            return false;
        }
        return memberRepository
                .findByLicensePlate(normalizedPlate)
                .map(membership -> membership.isActiveOn(checkoutDate))
                .orElse(false);
    }

    /**
     * 依商場消費金額換算可折抵停車時數（0 至 3 小時）。
     */
    public int calculateReceiptDeductionHours(int receiptAmount) {
        if (receiptAmount < 0) {
            throw new IllegalArgumentException("receiptAmount must not be negative");
        }
        if (receiptAmount >= RECEIPT_TIER_3_AMOUNT) {
            return 3;
        }
        if (receiptAmount >= RECEIPT_TIER_2_AMOUNT) {
            return 2;
        }
        if (receiptAmount >= RECEIPT_TIER_1_AMOUNT) {
            return 1;
        }
        return 0;
    }

    /**
     * 套用商場消費時數折抵，並保證折抵後應付金額最低為 0 元。
     */
    public int applyReceiptDeduction(int parkingFee, int deductionHours, int hourlyRate) {
        validateNonNegative(parkingFee, "parkingFee");
        validateNonNegative(deductionHours, "deductionHours");
        validateNonNegative(hourlyRate, "hourlyRate");
        int deductionAmount = deductionHours * hourlyRate;
        return Math.max(0, parkingFee - deductionAmount);
    }

    /**
     * 判定入場時間是否符合平日早鳥優惠資格（週一至週五 08:00 前入場）。
     */
    public boolean isEarlyBirdEligible(LocalDateTime entryTime) {
        Objects.requireNonNull(entryTime, "entryTime must not be null");
        DayOfWeek day = entryTime.getDayOfWeek();
        boolean weekday = day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
        return weekday && entryTime.toLocalTime().isBefore(EARLY_BIRD_CUTOFF);
    }

    /**
     * 計算套用會員與互斥優惠擇優後的應付純停車費。
     * 有效月租會員停車費免收；非會員或過期會員於身障、早鳥、消費折抵中擇最低應付金額。
     */
    public int calculatePayableParkingFee(
            String licensePlate,
            LocalDateTime entryTime,
            LocalDateTime exitTime,
            int parkingFee,
            boolean disabledDiscount,
            int receiptDeductionHours,
            int hourlyRate) {
        return evaluateBestDiscount(
                        licensePlate,
                        entryTime,
                        exitTime,
                        parkingFee,
                        disabledDiscount,
                        receiptDeductionHours,
                        hourlyRate)
                .payableFee();
    }

    /**
     * 計算含電動車充電費之最終應付總額（有效會員仍須另付充電費）。
     */
    public int calculateFinalPayableFee(
            String licensePlate,
            LocalDateTime entryTime,
            LocalDateTime exitTime,
            int parkingFee,
            int chargingFee,
            boolean disabledDiscount,
            int receiptDeductionHours,
            int hourlyRate) {
        validateNonNegative(chargingFee, "chargingFee");
        int payableParkingFee =
                calculatePayableParkingFee(
                        licensePlate,
                        entryTime,
                        exitTime,
                        parkingFee,
                        disabledDiscount,
                        receiptDeductionHours,
                        hourlyRate);
        return payableParkingFee + chargingFee;
    }

    /**
     * 依車主所持身障或早鳥資格與消費折抵券，回傳應套用之優惠名稱（供明細顯示與測試驗證）。
     */
    public String resolveAppliedDiscountName(
            String licensePlate,
            LocalDateTime entryTime,
            LocalDateTime exitTime,
            int parkingFee,
            boolean disabledDiscount,
            int receiptDeductionHours,
            int hourlyRate) {
        return evaluateBestDiscount(
                        licensePlate,
                        entryTime,
                        exitTime,
                        parkingFee,
                        disabledDiscount,
                        receiptDeductionHours,
                        hourlyRate)
                .discountName();
    }

    private DiscountEvaluation evaluateBestDiscount(
            String licensePlate,
            LocalDateTime entryTime,
            LocalDateTime exitTime,
            int parkingFee,
            boolean disabledDiscount,
            int receiptDeductionHours,
            int hourlyRate) {
        Objects.requireNonNull(licensePlate, "licensePlate must not be null");
        Objects.requireNonNull(entryTime, "entryTime must not be null");
        Objects.requireNonNull(exitTime, "exitTime must not be null");
        if (exitTime.isBefore(entryTime)) {
            throw new IllegalArgumentException("Exit time cannot be before entry time");
        }
        validateNonNegative(parkingFee, "parkingFee");
        validateNonNegative(receiptDeductionHours, "receiptDeductionHours");
        validateNonNegative(hourlyRate, "hourlyRate");

        if (isActiveMember(licensePlate, exitTime.toLocalDate())) {
            return new DiscountEvaluation("MONTHLY_MEMBER", 0);
        }

        int bestFee = parkingFee;
        String applied = "NONE";

        if (disabledDiscount) {
            int disabledFee = applyPercentDiscount(parkingFee, DISABLED_DISCOUNT_PERCENT);
            if (disabledFee < bestFee) {
                bestFee = disabledFee;
                applied = "DISABLED";
            }
        }
        if (isEarlyBirdEligible(entryTime)) {
            int earlyBirdFee = applyPercentDiscount(parkingFee, EARLY_BIRD_DISCOUNT_PERCENT);
            if (earlyBirdFee < bestFee) {
                bestFee = earlyBirdFee;
                applied = "EARLY_BIRD";
            }
        }
        if (receiptDeductionHours > 0) {
            int receiptFee = applyReceiptDeduction(parkingFee, receiptDeductionHours, hourlyRate);
            if (receiptFee < bestFee) {
                bestFee = receiptFee;
                applied = "RECEIPT_DEDUCTION";
            }
        }
        return new DiscountEvaluation(applied, bestFee);
    }

    private record DiscountEvaluation(String discountName, int payableFee) {}

    private String normalizeLicensePlate(String licensePlate) {
        return licensePlate.trim().toUpperCase(Locale.ROOT);
    }

    private int applyPercentDiscount(int fee, int discountPercent) {
        return fee * (100 - discountPercent) / 100;
    }

    private void validateNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new IllegalArgumentException(fieldName + " must not be negative");
        }
    }
}
