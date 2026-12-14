package com.parking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.parking.model.Membership;
import com.parking.repository.MemberRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * DiscountService 單元測試，依決策表驗證月租會員效期、消費折抵最低 0 元保護與互斥優惠擇優。
 */
class DiscountServiceTest {
        private MemberRepository memberRepository;
        private DiscountService discountService;

        @BeforeEach
        void setUp() {
                memberRepository = new MemberRepository();
                discountService = new DiscountService(memberRepository);

                memberRepository.save(
                                new Membership(
                                                "M-001",
                                                "MEM-1001",
                                                LocalDate.of(2026, 12, 1),
                                                LocalDate.of(2026, 12, 31)));
                memberRepository.save(
                                new Membership(
                                                "M-002",
                                                "EXP-1002",
                                                LocalDate.of(2026, 11, 1),
                                                LocalDate.of(2026, 12, 10)));
        }

        @Test
        void monthlyMemberValidationChecksExpiryBoundary() {
                assertTrue(discountService.isActiveMember("MEM-1001", LocalDate.of(2026, 12, 1)));
                assertTrue(discountService.isActiveMember("MEM-1001", LocalDate.of(2026, 12, 31)));
                assertFalse(discountService.isActiveMember("EXP-1002", LocalDate.of(2026, 12, 11)));
                assertFalse(discountService.isActiveMember("NON-9999", LocalDate.of(2026, 12, 11)));
        }

        @Test
        void activeMonthlyMemberPaysZeroParkingButStillPaysChargingFee() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 31, 9, 0);
                LocalDateTime exit = LocalDateTime.of(2026, 12, 31, 12, 0);

                assertEquals(
                                0,
                                discountService.calculatePayableParkingFee(
                                                "MEM-1001", entry, exit, 120, false, 0, 40));
                assertEquals(
                                200,
                                discountService.calculateFinalPayableFee(
                                                "MEM-1001", entry, exit, 120, 200, false, 0, 40));
        }

        @ParameterizedTest
        @CsvSource({
                        "0, 0",
                        "499, 0",
                        "500, 1",
                        "999, 1",
                        "1000, 2",
                        "1999, 2",
                        "2000, 3",
                        "5000, 3"
        })
        void calculateReceiptDeductionHoursMatchesSpendingTiers(int receiptAmount, int expectedHours) {
                assertEquals(expectedHours, discountService.calculateReceiptDeductionHours(receiptAmount));
        }

        @Test
        void receiptDeductionNeverProducesNegativeAmount() {
                assertEquals(0, discountService.applyReceiptDeduction(60, 2, 40));
                assertEquals(40, discountService.applyReceiptDeduction(120, 2, 40));
        }

        @Test
        void earlyBirdEligibilityRequiresWeekdayBeforeEightAm() {
                assertTrue(discountService.isEarlyBirdEligible(LocalDateTime.of(2026, 12, 11, 7, 59)));
                assertFalse(discountService.isEarlyBirdEligible(LocalDateTime.of(2026, 12, 11, 8, 0)));
                assertFalse(discountService.isEarlyBirdEligible(LocalDateTime.of(2026, 12, 12, 7, 30)));
        }

        @ParameterizedTest
        @CsvSource({
                        // plate, entryIso, exitIso, parkingFee, disabled, receiptHours, hourlyRate,
                        // expectedFee, expectedName
                        "MEM-1001, 2026-12-11T09:00, 2026-12-11T12:00, 120, false, 0, 40, 0, MONTHLY_MEMBER",
                        "MEM-1001, 2026-12-11T07:30, 2026-12-11T12:00, 120, true, 2, 40, 0, MONTHLY_MEMBER",
                        "EXP-1002, 2026-12-11T09:00, 2026-12-11T12:00, 120, false, 0, 40, 120, NONE",
                        "NON-0001, 2026-12-11T09:00, 2026-12-11T12:00, 120, true, 0, 40, 60, DISABLED",
                        "NON-0001, 2026-12-11T07:30, 2026-12-11T12:00, 120, false, 0, 40, 96, EARLY_BIRD",
                        "NON-0001, 2026-12-11T09:00, 2026-12-11T12:00, 120, false, 2, 40, 40, RECEIPT_DEDUCTION",
                        "NON-0001, 2026-12-11T09:00, 2026-12-11T12:00, 200, true, 2, 40, 100, DISABLED",
                        "NON-0001, 2026-12-11T09:00, 2026-12-11T12:00, 120, true, 2, 40, 40, RECEIPT_DEDUCTION",
                        "NON-0001, 2026-12-11T07:30, 2026-12-11T12:00, 200, true, 1, 40, 100, DISABLED",
                        "NON-0001, 2026-12-11T07:30, 2026-12-11T12:00, 100, false, 2, 40, 20, RECEIPT_DEDUCTION",
                        "NON-0001, 2026-12-11T09:00, 2026-12-11T10:30, 60, false, 2, 40, 0, RECEIPT_DEDUCTION"
        })
        void decisionTableSelectsBestMutuallyExclusiveDiscount(
                        String licensePlate,
                        String entryIso,
                        String exitIso,
                        int parkingFee,
                        boolean disabledDiscount,
                        int receiptHours,
                        int hourlyRate,
                        int expectedFee,
                        String expectedDiscountName) {
                LocalDateTime entry = LocalDateTime.parse(entryIso);
                LocalDateTime exit = LocalDateTime.parse(exitIso);

                assertEquals(
                                expectedFee,
                                discountService.calculatePayableParkingFee(
                                                licensePlate,
                                                entry,
                                                exit,
                                                parkingFee,
                                                disabledDiscount,
                                                receiptHours,
                                                hourlyRate));
                assertEquals(
                                expectedDiscountName,
                                discountService.resolveAppliedDiscountName(
                                                licensePlate,
                                                entry,
                                                exit,
                                                parkingFee,
                                                disabledDiscount,
                                                receiptHours,
                                                hourlyRate));
        }

        @Test
        void negativeInputsThrowIllegalArgumentException() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime exit = LocalDateTime.of(2026, 12, 11, 10, 0);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> discountService.calculateReceiptDeductionHours(-1));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> discountService.applyReceiptDeduction(-10, 1, 40));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> discountService.calculatePayableParkingFee("NON-0001", entry, exit, -1, false, 0,
                                                40));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> discountService.calculateFinalPayableFee("NON-0001", entry, exit, 100, -1, false,
                                                0, 40));
        }

        // 1. 測車牌大小寫/空白未正規化（目前會紅燈，回傳 false）
        @Test
        void isActiveMemberShouldHandleLowerCaseAndWhitespace() {
                assertTrue(discountService.isActiveMember("  mem-1001  ", LocalDate.of(2026, 12, 15)));
        }

        // 2. 測時間倒流（目前會紅燈，未拋出例外）
        @Test
        void shouldRejectExitTimeBeforeEntryTime() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 12, 0);
                LocalDateTime exit = LocalDateTime.of(2026, 12, 11, 9, 0);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> discountService.calculatePayableParkingFee(
                                                "NON-0001", entry, exit, 120, false, 0, 40));
        }

        @Test
        void isActiveMemberReturnsFalseForBlankPlate() {
                assertFalse(discountService.isActiveMember("   ", LocalDate.of(2026, 12, 15)));
        }

        @Test
        void isEarlyBirdEligibleReturnsFalseOnWeekends() {
                assertFalse(discountService.isEarlyBirdEligible(LocalDateTime.of(2026, 12, 12, 7, 30)));
                assertFalse(discountService.isEarlyBirdEligible(LocalDateTime.of(2026, 12, 13, 7, 30)));
        }

        @Test
        void evaluateBestDiscountReturnsZeroWhenParkingFeeIsZeroEvenWithDisabledDiscount() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime exit = LocalDateTime.of(2026, 12, 11, 9, 10);

                int payable = discountService.calculatePayableParkingFee(
                                "NON-0001", entry, exit, 0, true, 0, 40);

                assertEquals(0, payable);
        }
}
