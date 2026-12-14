package com.parking.service;

import com.parking.model.PaymentMethod;
import com.parking.model.PaymentRecord;
import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import com.parking.model.VehicleType;
import com.parking.repository.PaymentRepository;
import com.parking.repository.TicketRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 繳費與離場緩衝服務，負責現金找零、不足額拒絕、電子支付失敗處理、15 分鐘離場緩衝與 OVERSTAY 補繳狀態轉換。
 */
public class PaymentService {
    public static final int POST_PAYMENT_GRACE_MINUTES = 15;

    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final SpotService spotService;
    private final BillingService billingService;
    private final DiscountService discountService;
    private final ElectronicPaymentGateway electronicPaymentGateway;
    private final AtomicLong paymentSequence = new AtomicLong(1);

    public PaymentService(
            TicketRepository ticketRepository,
            PaymentRepository paymentRepository,
            SpotService spotService,
            BillingService billingService,
            DiscountService discountService) {
        this(
                ticketRepository,
                paymentRepository,
                spotService,
                billingService,
                discountService,
                (ticketId, amount) -> true);
    }

    public PaymentService(
            TicketRepository ticketRepository,
            PaymentRepository paymentRepository,
            SpotService spotService,
            BillingService billingService,
            DiscountService discountService,
            ElectronicPaymentGateway electronicPaymentGateway) {
        this.ticketRepository =
                Objects.requireNonNull(ticketRepository, "ticketRepository must not be null");
        this.paymentRepository =
                Objects.requireNonNull(paymentRepository, "paymentRepository must not be null");
        this.spotService = Objects.requireNonNull(spotService, "spotService must not be null");
        this.billingService =
                Objects.requireNonNull(billingService, "billingService must not be null");
        this.discountService =
                Objects.requireNonNull(discountService, "discountService must not be null");
        this.electronicPaymentGateway =
                Objects.requireNonNull(
                        electronicPaymentGateway, "electronicPaymentGateway must not be null");
    }

    /**
     * 計算票券於指定時間結帳時的應付金額（含優惠折抵；若為 OVERSTAY 則扣除已繳金額）。
     */
    public int calculateAmountDue(
            Ticket ticket,
            LocalDateTime paymentTime,
            boolean disabledDiscount,
            int receiptDeductionHours) {
        Objects.requireNonNull(ticket, "ticket must not be null");
        Objects.requireNonNull(paymentTime, "paymentTime must not be null");
        if (paymentTime.isBefore(ticket.getEntryTime())) {
            throw new IllegalArgumentException("Payment time cannot be before entry time");
        }

        int parkingFee =
                billingService.calculateParkingFee(
                        ticket.getVehicleType(), ticket.getEntryTime(), paymentTime);
        int chargingFee = 0;
        if (ticket.getVehicleType() == VehicleType.ELECTRIC_CAR) {
            chargingFee =
                    billingService.calculateChargingFee(
                            ticket.getChargingKwh(), ticket.getChargingOvertimeMinutes());
        }
        int hourlyRate = billingService.getUnitRate(ticket.getVehicleType(), ticket.getEntryTime()) * 2;
        int discountedTotal =
                discountService.calculateFinalPayableFee(
                        ticket.getLicensePlate(),
                        ticket.getEntryTime(),
                        paymentTime,
                        parkingFee,
                        chargingFee,
                        disabledDiscount,
                        receiptDeductionHours,
                        hourlyRate);
        if (ticket.getStatus() == TicketStatus.OVERSTAY) {
            return Math.max(0, discountedTotal - ticket.getPaidAmount());
        }
        return discountedTotal;
    }

    /**
     * 執行結帳付款（無額外優惠參數之簡化多載）。
     */
    public PaymentRecord pay(
            String ticketId,
            PaymentMethod paymentMethod,
            int amountTendered,
            LocalDateTime paymentTime) {
        return pay(ticketId, paymentMethod, amountTendered, paymentTime, false, 0);
    }

    /**
     * 執行結帳付款，驗證金額與電子支付授權，成功後將票券轉為 PAID 並記錄交易。
     */
    public PaymentRecord pay(
            String ticketId,
            PaymentMethod paymentMethod,
            int amountTendered,
            LocalDateTime paymentTime,
            boolean disabledDiscount,
            int receiptDeductionHours) {
        Objects.requireNonNull(ticketId, "ticketId must not be null");
        Objects.requireNonNull(paymentMethod, "paymentMethod must not be null");
        Objects.requireNonNull(paymentTime, "paymentTime must not be null");
        if (amountTendered < 0) {
            throw new IllegalArgumentException("amountTendered must not be negative");
        }

        Ticket ticket = getTicketOrThrow(ticketId);
        TicketStatus status = ticket.getStatus();
        if (status != TicketStatus.PARKED && status != TicketStatus.OVERSTAY) {
            throw new IllegalStateException("Ticket is not payable in status: " + status);
        }
        if (status == TicketStatus.OVERSTAY) {
            if (ticket.getPaidTime() != null && paymentTime.isBefore(ticket.getPaidTime())) {
                throw new IllegalArgumentException(
                        "Supplementary payment time cannot be before paidTime");
            }
            if (ticket.getOverstayTime() != null
                    && paymentTime.isBefore(ticket.getOverstayTime())) {
                throw new IllegalArgumentException(
                        "Supplementary payment time cannot be before overstayTime");
            }
        }

        int amountDue =
                calculateAmountDue(ticket, paymentTime, disabledDiscount, receiptDeductionHours);
        int amountPaid;
        int changeAmount;

        if (paymentMethod == PaymentMethod.CASH) {
            if (amountTendered < amountDue) {
                throw new IllegalArgumentException(
                        "Insufficient cash payment: due " + amountDue + ", tendered " + amountTendered);
            }
            amountPaid = amountTendered;
            changeAmount = amountTendered - amountDue;
        } else {
            if (amountDue > 0 && !electronicPaymentGateway.charge(ticketId, amountDue)) {
                throw new IllegalStateException("Electronic payment authorization failed");
            }
            amountPaid = amountDue;
            changeAmount = 0;
        }

        TicketStatus previousStatus = ticket.getStatus();
        LocalDateTime previousPaidTime = ticket.getPaidTime();
        int previousPaidAmount = ticket.getPaidAmount();
        LocalDateTime previousOverstayTime = ticket.getOverstayTime();

        ticket.setStatus(TicketStatus.PAID);
        ticket.setPaidTime(paymentTime);
        ticket.setPaidAmount(previousPaidAmount + amountDue);
        ticket.setOverstayTime(null);

        boolean ticketSaved = false;
        try {
            ticketRepository.save(ticket);
            ticketSaved = true;

            String paymentId = "PAY-" + paymentSequence.getAndIncrement();
            PaymentRecord record =
                    new PaymentRecord(
                            paymentId,
                            ticket.getTicketId(),
                            ticket.getLicensePlate(),
                            ticket.getVehicleType(),
                            paymentMethod,
                            amountDue,
                            amountPaid,
                            changeAmount,
                            0,
                            paymentTime);
            paymentRepository.save(record);
            return record;
        } catch (RuntimeException ex) {
            ticket.setStatus(previousStatus);
            ticket.setPaidTime(previousPaidTime);
            ticket.setPaidAmount(previousPaidAmount);
            ticket.setOverstayTime(previousOverstayTime);
            if (ticketSaved) {
                ticketRepository.save(ticket);
            }
            throw ex;
        }
    }

    /**
     * 處理出口離場：若於繳費後 15 分鐘（含）內離場則轉為 EXITED 並釋放車位；
     * 若超過 15 分鐘則轉為 OVERSTAY 要求補繳差額。
     */
    public Ticket processExit(String ticketId, LocalDateTime exitTime) {
        Objects.requireNonNull(ticketId, "ticketId must not be null");
        Objects.requireNonNull(exitTime, "exitTime must not be null");

        Ticket ticket = getTicketOrThrow(ticketId);
        if (ticket.getStatus() != TicketStatus.PAID) {
            throw new IllegalStateException(
                    "Ticket must be PAID before exiting, current status: " + ticket.getStatus());
        }
        LocalDateTime paidTime = ticket.getPaidTime();
        if (paidTime == null) {
            throw new IllegalStateException("Paid ticket is missing paidTime: " + ticketId);
        }
        if (exitTime.isBefore(paidTime)) {
            throw new IllegalArgumentException("Exit time cannot be before paid time");
        }

        Duration sincePaid = Duration.between(paidTime, exitTime);
        if (sincePaid.compareTo(Duration.ofMinutes(POST_PAYMENT_GRACE_MINUTES)) <= 0) {
            ticket.setStatus(TicketStatus.EXITED);
            ticket.setExitTime(exitTime);
            ticketRepository.save(ticket);
            spotService.releaseSpot(ticket.getSpotId());
        } else {
            ticket.setStatus(TicketStatus.OVERSTAY);
            ticket.setOverstayTime(exitTime);
            ticketRepository.save(ticket);
        }
        return ticket;
    }

    private Ticket getTicketOrThrow(String ticketId) {
        return ticketRepository
                .findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketId));
    }
}
