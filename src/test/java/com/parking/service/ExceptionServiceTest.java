package com.parking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.parking.model.ParkingSpot;
import com.parking.model.PaymentMethod;
import com.parking.model.PaymentRecord;
import com.parking.model.SpotStatus;
import com.parking.model.SpotType;
import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import com.parking.model.VehicleType;
import com.parking.repository.BlacklistRepository;
import com.parking.repository.PaymentRepository;
import com.parking.repository.SpotRepository;
import com.parking.repository.TicketRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * ExceptionService 單元測試，覆蓋遺失票券補登罰金結算、無效時間區間防呆與黑名單／欠費管理。
 */
class ExceptionServiceTest {
        private SpotRepository spotRepository;
        private TicketRepository ticketRepository;
        private PaymentRepository paymentRepository;
        private BlacklistRepository blacklistRepository;
        private SpotService spotService;
        private BillingService billingService;
        private EntryService entryService;
        private ExceptionService exceptionService;

        @BeforeEach
        void setUp() {
                spotRepository = new SpotRepository();
                ticketRepository = new TicketRepository();
                paymentRepository = new PaymentRepository();
                blacklistRepository = new BlacklistRepository();
                spotService = new SpotService(spotRepository);
                billingService = new BillingService();
                entryService = new EntryService(spotService, ticketRepository, blacklistRepository);
                exceptionService = new ExceptionService(
                                ticketRepository,
                                paymentRepository,
                                blacklistRepository,
                                spotService,
                                billingService);

                spotService.registerSpot(new ParkingSpot("R-01", SpotType.REGULAR));
        }

        @Test
        void reportAndSettleLostTicketChargesPenaltyAndReleasesSpot() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime settleTime = LocalDateTime.of(2026, 12, 11, 10, 0); // parking 40 + penalty 500 = 540
                Ticket ticket = entryService.enter("ABC-1234", VehicleType.CAR, entry);

                Ticket lostTicket = exceptionService.reportLostTicket("  abc-1234 ");
                assertEquals(TicketStatus.LOST, lostTicket.getStatus());
                assertEquals(540, exceptionService.calculateLostTicketFee("ABC-1234", settleTime));

                PaymentRecord record = exceptionService.settleLostTicket(
                                "ABC-1234", PaymentMethod.CASH, 600, settleTime);

                assertEquals(540, record.getAmountDue());
                assertEquals(600, record.getAmountPaid());
                assertEquals(60, record.getChangeAmount());
                assertEquals(ExceptionService.LOST_TICKET_PENALTY, record.getPenaltyAmount());
                assertEquals(TicketStatus.EXITED, ticket.getStatus());
                assertEquals(settleTime, ticket.getExitTime());
                assertEquals(
                                SpotStatus.AVAILABLE, spotRepository.findById("R-01").orElseThrow().getStatus());
        }

        @Test
        void insufficientCashForLostTicketIsRejectedWithoutReleasingSpot() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime settleTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                Ticket ticket = entryService.enter("ABC-2222", VehicleType.CAR, entry);
                exceptionService.reportLostTicket("ABC-2222");

                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.settleLostTicket(
                                                "ABC-2222", PaymentMethod.CASH, 500, settleTime));

                assertEquals(TicketStatus.LOST, ticket.getStatus());
                assertEquals(
                                SpotStatus.OCCUPIED, spotRepository.findById("R-01").orElseThrow().getStatus());
        }

        @Test
        void invalidTimeRangeThrowsIllegalArgumentException() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 12, 0);
                LocalDateTime earlierExit = LocalDateTime.of(2026, 12, 11, 11, 0);
                entryService.enter("ABC-3333", VehicleType.CAR, entry);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.validateTimeRange(entry, earlierExit));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.calculateLostTicketFee("ABC-3333", earlierExit));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.settleLostTicket(
                                                "ABC-3333", PaymentMethod.ELECTRONIC, 500, earlierExit));
        }

        @Test
        void blacklistBlocksEntryUntilBalanceIsSettled() {
                exceptionService.addToBlacklist("bad-0001", 300);
                assertTrue(exceptionService.isBlacklisted("BAD-0001"));
                assertEquals(300, exceptionService.getUnpaidAmount("BAD-0001"));

                assertThrows(
                                IllegalStateException.class,
                                () -> entryService.enter(
                                                "BAD-0001",
                                                VehicleType.CAR,
                                                LocalDateTime.of(2026, 12, 11, 9, 0)));

                int remainingChange = exceptionService.settleBlacklistBalance("BAD-0001", 100);
                assertEquals(0, remainingChange);
                assertEquals(200, exceptionService.getUnpaidAmount("BAD-0001"));
                assertTrue(exceptionService.isBlacklisted("BAD-0001"));

                int finalChange = exceptionService.settleBlacklistBalance("BAD-0001", 250);
                assertEquals(50, finalChange);
                assertFalse(exceptionService.isBlacklisted("BAD-0001"));

                Ticket ticket = entryService.enter(
                                "BAD-0001", VehicleType.CAR, LocalDateTime.of(2026, 12, 11, 9, 30));
                assertEquals(TicketStatus.PARKED, ticket.getStatus());
        }

        @Test
        void invalidOperationsThrowExpectedExceptions() {
                assertThrows(
                                IllegalArgumentException.class, () -> exceptionService.reportLostTicket("  "));
                assertThrows(
                                IllegalStateException.class, () -> exceptionService.reportLostTicket("NO-TICKET"));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.settleBlacklistBalance("BAD-0001", 0));
                assertThrows(
                                IllegalStateException.class,
                                () -> exceptionService.settleBlacklistBalance("NOT-LISTED", 100));
        }

        @Test
        void settleLostTicketShouldNotKeepPaymentRecordWhenSpotReleaseFails() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime settleTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                Ticket ticket = entryService.enter("ERR-9999", VehicleType.CAR, entry);
                exceptionService.reportLostTicket("ERR-9999");

                // 刻意先把車位設成 AVAILABLE，讓 releaseSpot() 拋出 IllegalStateException
                spotService.releaseSpot(ticket.getSpotId());

                assertThrows(
                                IllegalStateException.class,
                                () -> exceptionService.settleLostTicket(
                                                "ERR-9999", PaymentMethod.CASH, 600, settleTime));

                // 預期：交易失敗不該留下任何繳費紀錄（目前會紅燈，因為 paymentRepository 已經存進去了！）
                assertTrue(paymentRepository.findByTicketId(ticket.getTicketId()).isEmpty());
        }

        @Test
        void settleLostTicketWithElectronicMethodAndNegativeTenderedBranches() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime settleTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                Ticket ticket = entryService.enter("ELC-1001", VehicleType.CAR, entry);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.settleLostTicket(
                                                "ELC-1001", PaymentMethod.ELECTRONIC, -1, settleTime));

                PaymentRecord record = exceptionService.settleLostTicket(
                                "ELC-1001", PaymentMethod.ELECTRONIC, 0, settleTime);

                assertEquals(540, record.getAmountDue());
                assertEquals(540, record.getAmountPaid());
                assertEquals(0, record.getChangeAmount());
                assertEquals(TicketStatus.EXITED, ticket.getStatus());
        }

        @Test
        void settleLostTicketRollsBackWhenPaymentSaveFailsAndWhenTicketSaveFails() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime settleTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                Ticket ticket = entryService.enter("RBK-1001", VehicleType.CAR, entry);

                PaymentRepository failingPaymentRepo = new PaymentRepository() {
                        @Override
                        public void save(PaymentRecord record) {
                                throw new IllegalStateException("payment storage failure");
                        }
                };
                ExceptionService failingPaymentService = new ExceptionService(
                                ticketRepository, failingPaymentRepo, blacklistRepository, spotService, billingService);

                assertThrows(
                                IllegalStateException.class,
                                () -> failingPaymentService.settleLostTicket(
                                                "RBK-1001", PaymentMethod.CASH, 600, settleTime));
                assertEquals(TicketStatus.PARKED, ticket.getStatus());

                TicketRepository failingTicketRepo = new TicketRepository() {
                        @Override
                        public java.util.Optional<Ticket> findByLicensePlateAndStatus(
                                        String licensePlate, TicketStatus status) {
                                return ticketRepository.findByLicensePlateAndStatus(licensePlate, status);
                        }

                        @Override
                        public void save(Ticket t) {
                                throw new IllegalStateException("ticket storage failure");
                        }
                };
                ExceptionService failingTicketService = new ExceptionService(
                                failingTicketRepo, paymentRepository, blacklistRepository, spotService, billingService);

                assertThrows(
                                IllegalStateException.class,
                                () -> failingTicketService.settleLostTicket(
                                                "RBK-1001", PaymentMethod.CASH, 600, settleTime));
                assertEquals(TicketStatus.PARKED, ticket.getStatus());
        }

        @Test
        void blacklistChecksHandleNullAndBlankPlates() {
                assertFalse(exceptionService.isBlacklisted(null));
                assertFalse(exceptionService.isBlacklisted("   "));
                assertEquals(0, exceptionService.getUnpaidAmount(null));
                assertEquals(0, exceptionService.getUnpaidAmount("   "));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.addToBlacklist(null, 100));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> exceptionService.addToBlacklist("   ", 100));
        }
}
