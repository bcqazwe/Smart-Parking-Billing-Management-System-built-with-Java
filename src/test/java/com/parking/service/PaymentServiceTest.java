package com.parking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import com.parking.repository.MemberRepository;
import com.parking.repository.PaymentRepository;
import com.parking.repository.SpotRepository;
import com.parking.repository.TicketRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * PaymentService 單元測試，覆蓋現金找零、不足額拒絕、電子支付失敗、15 分鐘離場緩衝與 OVERSTAY 補繳狀態轉換。
 */
class PaymentServiceTest {
        private SpotRepository spotRepository;
        private TicketRepository ticketRepository;
        private PaymentRepository paymentRepository;
        private SpotService spotService;
        private BillingService billingService;
        private DiscountService discountService;
        private PaymentService paymentService;

        @BeforeEach
        void setUp() {
                spotRepository = new SpotRepository();
                ticketRepository = new TicketRepository();
                paymentRepository = new PaymentRepository();
                spotService = new SpotService(spotRepository);
                billingService = new BillingService();
                discountService = new DiscountService(new MemberRepository());

                spotService.registerSpot(new ParkingSpot("R-01", SpotType.REGULAR));
                paymentService = new PaymentService(
                                ticketRepository,
                                paymentRepository,
                                spotService,
                                billingService,
                                discountService);
        }

        private Ticket createParkedTicket(String ticketId, String plate, LocalDateTime entryTime) {
                ParkingSpot spot = spotService.allocateSpot(VehicleType.CAR);
                Ticket ticket = new Ticket(ticketId, plate, VehicleType.CAR, spot.getSpotId(), entryTime);
                ticketRepository.save(ticket);
                return ticket;
        }

        @Test
        void cashPaymentCalculatesChangeAndTransitionsToPaid() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime payTime = LocalDateTime.of(2026, 12, 11, 10, 30); // 3 units = 60
                Ticket ticket = createParkedTicket("T-01", "ABC-1234", entry);

                PaymentRecord record = paymentService.pay("T-01", PaymentMethod.CASH, 100, payTime);

                assertEquals(60, record.getAmountDue());
                assertEquals(100, record.getAmountPaid());
                assertEquals(40, record.getChangeAmount());
                assertEquals(TicketStatus.PAID, ticket.getStatus());
                assertEquals(payTime, ticket.getPaidTime());
                assertEquals(60, ticket.getPaidAmount());
                assertEquals(1, paymentRepository.findByTicketId("T-01").size());
        }

        @Test
        void insufficientCashPaymentIsRejectedAndPreservesParkedStatus() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime payTime = LocalDateTime.of(2026, 12, 11, 10, 30); // due 60
                Ticket ticket = createParkedTicket("T-02", "ABC-2222", entry);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.pay("T-02", PaymentMethod.CASH, 50, payTime));

                assertEquals(TicketStatus.PARKED, ticket.getStatus());
                assertTrue(paymentRepository.findByTicketId("T-02").isEmpty());
        }

        @Test
        void electronicPaymentFailurePreservesParkedStatusAndAllowsRetryWithCash() {
                PaymentService failingGatewayService = new PaymentService(
                                ticketRepository,
                                paymentRepository,
                                spotService,
                                billingService,
                                discountService,
                                (ticketId, amount) -> false);

                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime payTime = LocalDateTime.of(2026, 12, 11, 10, 0); // due 40
                Ticket ticket = createParkedTicket("T-03", "ABC-3333", entry);

                assertThrows(
                                IllegalStateException.class,
                                () -> failingGatewayService.pay("T-03", PaymentMethod.ELECTRONIC, 40, payTime));
                assertEquals(TicketStatus.PARKED, ticket.getStatus());

                PaymentRecord cashRetry = failingGatewayService.pay("T-03", PaymentMethod.CASH, 40, payTime);
                assertEquals(0, cashRetry.getChangeAmount());
                assertEquals(TicketStatus.PAID, ticket.getStatus());
        }

        @Test
        void exitWithin15MinutesGraceTransitionsToExitedAndReleasesSpot() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime payTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                LocalDateTime exitTime = LocalDateTime.of(2026, 12, 11, 10, 15);
                createParkedTicket("T-04", "ABC-4444", entry);

                paymentService.pay("T-04", PaymentMethod.ELECTRONIC, 40, payTime);
                Ticket exited = paymentService.processExit("T-04", exitTime);

                assertEquals(TicketStatus.EXITED, exited.getStatus());
                assertEquals(exitTime, exited.getExitTime());
                assertEquals(
                                SpotStatus.AVAILABLE, spotRepository.findById("R-01").orElseThrow().getStatus());
        }

        @Test
        void overstayAfterGraceTransitionsToOverstayThenSupplementaryPaymentAllowsExit() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime firstPayTime = LocalDateTime.of(2026, 12, 11, 10, 0); // 40
                LocalDateTime lateExitTime = LocalDateTime.of(2026, 12, 11, 10, 16); // 16 mins -> OVERSTAY
                LocalDateTime secondPayTime = LocalDateTime.of(2026, 12, 11, 10, 20); // total 60, diff 20
                LocalDateTime finalExitTime = LocalDateTime.of(2026, 12, 11, 10, 30);

                Ticket ticket = createParkedTicket("T-05", "ABC-5555", entry);
                paymentService.pay("T-05", PaymentMethod.CASH, 40, firstPayTime);

                Ticket overstay = paymentService.processExit("T-05", lateExitTime);
                assertEquals(TicketStatus.OVERSTAY, overstay.getStatus());
                assertEquals(
                                SpotStatus.OCCUPIED, spotRepository.findById("R-01").orElseThrow().getStatus());

                PaymentRecord supplementary = paymentService.pay("T-05", PaymentMethod.CASH, 50, secondPayTime);
                assertEquals(20, supplementary.getAmountDue());
                assertEquals(30, supplementary.getChangeAmount());
                assertEquals(TicketStatus.PAID, ticket.getStatus());
                assertEquals(60, ticket.getPaidAmount());

                Ticket exited = paymentService.processExit("T-05", finalExitTime);
                assertEquals(TicketStatus.EXITED, exited.getStatus());
                assertEquals(
                                SpotStatus.AVAILABLE, spotRepository.findById("R-01").orElseThrow().getStatus());
        }

        @Test
        void invalidStateTransitionsAndNegativeInputsThrow() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                createParkedTicket("T-06", "ABC-6666", entry);

                assertThrows(
                                IllegalStateException.class,
                                () -> paymentService.processExit("T-06", LocalDateTime.of(2026, 12, 11, 9, 10)));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.pay("T-06", PaymentMethod.CASH, -1, entry));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.pay("UNKNOWN", PaymentMethod.CASH, 100, entry));

                paymentService.pay("T-06", PaymentMethod.CASH, 40, LocalDateTime.of(2026, 12, 11, 10, 0));
                assertThrows(
                                IllegalStateException.class,
                                () -> paymentService.pay("T-06", PaymentMethod.CASH, 40,
                                                LocalDateTime.of(2026, 12, 11, 10, 5)));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.processExit("T-06", LocalDateTime.of(2026, 12, 11, 9, 55)));
        }

        @Test
        void paymentShouldRollbackTicketStatusWhenPaymentRecordSaveFails() {
                PaymentRepository failingPaymentRepo = new PaymentRepository() {
                        @Override
                        public void save(PaymentRecord record) {
                                throw new RuntimeException("DB write failed");
                        }
                };
                PaymentService serviceWithFailingRepo = new PaymentService(
                                ticketRepository,
                                failingPaymentRepo,
                                spotService,
                                billingService,
                                discountService);

                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime payTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                Ticket ticket = createParkedTicket("T-FAIL-1", "ERR-0001", entry);

                assertThrows(
                                RuntimeException.class,
                                () -> serviceWithFailingRepo.pay("T-FAIL-1", PaymentMethod.CASH, 100, payTime));

                // 預期：存檔失敗應該要回滾，票券不能變成 PAID（目前沒回滾，這裡會紅燈！）
                assertEquals(TicketStatus.PARKED, ticket.getStatus());
                assertEquals(0, ticket.getPaidAmount());
        }

        @Test
        void overstaySupplementaryPaymentBeforeLateExitTimeShouldBeRejected() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime firstPayTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                LocalDateTime lateExitTime = LocalDateTime.of(2026, 12, 11, 10, 16); // 判定 OVERSTAY
                LocalDateTime cheatPayTime = LocalDateTime.of(2026, 12, 11, 10, 5); // 刻意傳比 10:16 早的時間

                createParkedTicket("T-CHEAT", "CHT-0001", entry);
                paymentService.pay("T-CHEAT", PaymentMethod.CASH, 40, firstPayTime);
                paymentService.processExit("T-CHEAT", lateExitTime);

                // 預期：應該拋出 IllegalArgumentException，目前沒有記錄 lateExitTime 所以不會拋（會紅燈！）
                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.pay("T-CHEAT", PaymentMethod.CASH, 100, cheatPayTime));
        }

        @Test
        void zeroAmountElectronicPaymentSkipsGatewayCharge() {
                PaymentService strictGatewayService = new PaymentService(
                                ticketRepository,
                                paymentRepository,
                                spotService,
                                billingService,
                                discountService,
                                (ticketId, amount) -> {
                                        throw new AssertionError("Should not call gateway for 0 amount!");
                                });

                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime payTime = LocalDateTime.of(2026, 12, 11, 9, 10); // 15 分鐘免費寬限期內 -> 0 元
                Ticket ticket = createParkedTicket("T-FREE", "FRE-0001", entry);

                PaymentRecord record = strictGatewayService.pay("T-FREE", PaymentMethod.ELECTRONIC, 0, payTime);

                assertEquals(0, record.getAmountDue());
                assertEquals(TicketStatus.PAID, ticket.getStatus());
        }

        @Test
        void calculateAmountDueRejectsTimeBeforeEntryAndIncludesElectricChargingFee() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                spotService.registerSpot(new ParkingSpot("EV-01", SpotType.EV_CHARGING));
                ParkingSpot evSpot = spotService.allocateSpot(VehicleType.ELECTRIC_CAR);
                Ticket evTicket = new Ticket("T-EV", "EV-1001", VehicleType.ELECTRIC_CAR, evSpot.getSpotId(), entry);
                evTicket.setChargingKwh(10.0);
                evTicket.setChargingOvertimeMinutes(0);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.calculateAmountDue(evTicket, entry.minusMinutes(1), false, 0));

                // 1 hour ELECTRIC_CAR parking (50) + 10 kWh * 10 (100) = 150
                int due = paymentService.calculateAmountDue(evTicket, entry.plusHours(1), false, 0);
                assertEquals(150, due);
        }

        @Test
        void overstayValidationRejectsPaymentBeforePaidTimeOrOverstayTime() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime paidTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                LocalDateTime overstayTime = LocalDateTime.of(2026, 12, 11, 10, 20);
                Ticket ticket = createParkedTicket("T-OVS", "OVS-1001", entry);
                ticket.setStatus(TicketStatus.OVERSTAY);
                ticket.setPaidTime(paidTime);
                ticket.setOverstayTime(overstayTime);
                ticket.setPaidAmount(40);
                ticketRepository.save(ticket);

                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.pay("T-OVS", PaymentMethod.CASH, 100, paidTime.minusMinutes(1)));
                assertThrows(
                                IllegalArgumentException.class,
                                () -> paymentService.pay("T-OVS", PaymentMethod.CASH, 100, overstayTime.minusMinutes(1)));

                // Also test OVERSTAY when paidTime and overstayTime are null
                ticket.setPaidTime(null);
                ticket.setOverstayTime(null);
                PaymentRecord record = paymentService.pay("T-OVS", PaymentMethod.CASH, 100, overstayTime.plusMinutes(10));
                assertEquals(TicketStatus.PAID, ticket.getStatus());
                assertTrue(record.getAmountDue() >= 0);
        }

        @Test
        void payRollsBackTicketWhenSaveFails() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                LocalDateTime payTime = LocalDateTime.of(2026, 12, 11, 10, 0);
                Ticket ticket = createParkedTicket("T-RBK", "RBK-2001", entry);

                PaymentRepository failingPaymentRepo = new PaymentRepository() {
                        @Override
                        public void save(PaymentRecord record) {
                                throw new IllegalStateException("payment save failed");
                        }
                };
                PaymentService failingPaymentService = new PaymentService(
                                ticketRepository, failingPaymentRepo, spotService, billingService, discountService);

                assertThrows(
                                IllegalStateException.class,
                                () -> failingPaymentService.pay("T-RBK", PaymentMethod.CASH, 100, payTime));
                assertEquals(TicketStatus.PARKED, ticket.getStatus());
                assertEquals(0, ticket.getPaidAmount());

                TicketRepository failingTicketRepo = new TicketRepository() {
                        @Override
                        public java.util.Optional<Ticket> findById(String ticketId) {
                                return ticketRepository.findById(ticketId);
                        }

                        @Override
                        public void save(Ticket t) {
                                throw new IllegalStateException("ticket save failed");
                        }
                };
                PaymentService failingTicketService = new PaymentService(
                                failingTicketRepo, paymentRepository, spotService, billingService, discountService);

                assertThrows(
                                IllegalStateException.class,
                                () -> failingTicketService.pay("T-RBK", PaymentMethod.CASH, 100, payTime));
                assertEquals(TicketStatus.PARKED, ticket.getStatus());
        }

        @Test
        void processExitRejectsPaidTicketWithoutPaidTime() {
                LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
                Ticket ticket = createParkedTicket("T-NPT", "NPT-1001", entry);
                ticket.setStatus(TicketStatus.PAID);
                ticket.setPaidTime(null);
                ticketRepository.save(ticket);

                assertThrows(
                                IllegalStateException.class,
                                () -> paymentService.processExit("T-NPT", entry.plusMinutes(10)));
        }
}
