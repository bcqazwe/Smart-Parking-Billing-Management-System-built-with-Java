package com.parking.service;

import com.parking.model.PaymentMethod;
import com.parking.model.PaymentRecord;
import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import com.parking.repository.BlacklistRepository;
import com.parking.repository.PaymentRepository;
import com.parking.repository.TicketRepository;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 異常處理與黑名單管理服務，負責遺失票券補登罰金結算、無效時間區間防呆與黑名單／欠費管理。
 */
public class ExceptionService {
    public static final int LOST_TICKET_PENALTY = 500;

    private final TicketRepository ticketRepository;
    private final PaymentRepository paymentRepository;
    private final BlacklistRepository blacklistRepository;
    private final SpotService spotService;
    private final BillingService billingService;
    private final AtomicLong paymentSequence = new AtomicLong(1);

    public ExceptionService(
            TicketRepository ticketRepository,
            PaymentRepository paymentRepository,
            BlacklistRepository blacklistRepository,
            SpotService spotService,
            BillingService billingService) {
        this.ticketRepository =
                Objects.requireNonNull(ticketRepository, "ticketRepository must not be null");
        this.paymentRepository =
                Objects.requireNonNull(paymentRepository, "paymentRepository must not be null");
        this.blacklistRepository =
                Objects.requireNonNull(blacklistRepository, "blacklistRepository must not be null");
        this.spotService = Objects.requireNonNull(spotService, "spotService must not be null");
        this.billingService =
                Objects.requireNonNull(billingService, "billingService must not be null");
    }

    /**
     * 驗證離場／結帳時間不得早於入場時間，否則拋出 IllegalArgumentException。
     */
    public void validateTimeRange(LocalDateTime entryTime, LocalDateTime exitTime) {
        Objects.requireNonNull(entryTime, "entryTime must not be null");
        Objects.requireNonNull(exitTime, "exitTime must not be null");
        if (exitTime.isBefore(entryTime)) {
            throw new IllegalArgumentException("Exit time cannot be before entry time");
        }
    }

    /**
     * 依車牌查詢場內 PARKED 票券並標記為 LOST 遺失狀態。
     */
    public Ticket reportLostTicket(String licensePlate) {
        String normalizedPlate = normalizeRequiredPlate(licensePlate);
        Ticket ticket =
                ticketRepository
                        .findByLicensePlateAndStatus(normalizedPlate, TicketStatus.PARKED)
                        .orElseThrow(
                                () ->
                                        new IllegalStateException(
                                                "No parked ticket found for license plate: "
                                                        + normalizedPlate));
        ticket.setStatus(TicketStatus.LOST);
        ticketRepository.save(ticket);
        return ticket;
    }

    /**
     * 計算遺失票券之應付總額（實際停車與充電費用 + 固定遺失罰金）。
     */
    public int calculateLostTicketFee(String licensePlate, LocalDateTime settlementTime) {
        Objects.requireNonNull(settlementTime, "settlementTime must not be null");
        String normalizedPlate = normalizeRequiredPlate(licensePlate);
        Ticket ticket = findLostOrParkedTicketOrThrow(normalizedPlate);
        validateTimeRange(ticket.getEntryTime(), settlementTime);
        int usageFee = billingService.calculateTotalFee(ticket, settlementTime);
        return usageFee + LOST_TICKET_PENALTY;
    }

    /**
     * 辦理遺失票券補登結清（含固定罰金與停車費），成功後轉為 EXITED、記錄罰金明細並釋放車位。
     */
    public PaymentRecord settleLostTicket(
            String licensePlate,
            PaymentMethod paymentMethod,
            int amountTendered,
            LocalDateTime settlementTime) {
        Objects.requireNonNull(paymentMethod, "paymentMethod must not be null");
        Objects.requireNonNull(settlementTime, "settlementTime must not be null");
        if (amountTendered < 0) {
            throw new IllegalArgumentException("amountTendered must not be negative");
        }

        String normalizedPlate = normalizeRequiredPlate(licensePlate);
        Ticket ticket = findLostOrParkedTicketOrThrow(normalizedPlate);
        validateTimeRange(ticket.getEntryTime(), settlementTime);

        int usageFee = billingService.calculateTotalFee(ticket, settlementTime);
        int totalDue = usageFee + LOST_TICKET_PENALTY;
        int amountPaid;
        int changeAmount;

        if (paymentMethod == PaymentMethod.CASH) {
            if (amountTendered < totalDue) {
                throw new IllegalArgumentException(
                        "Insufficient cash payment for lost ticket: due "
                                + totalDue
                                + ", tendered "
                                + amountTendered);
            }
            amountPaid = amountTendered;
            changeAmount = amountTendered - totalDue;
        } else {
            amountPaid = totalDue;
            changeAmount = 0;
        }

        TicketStatus previousStatus = ticket.getStatus();
        LocalDateTime previousPaidTime = ticket.getPaidTime();
        LocalDateTime previousExitTime = ticket.getExitTime();
        int previousPaidAmount = ticket.getPaidAmount();

        ticket.setStatus(TicketStatus.EXITED);
        ticket.setPaidTime(settlementTime);
        ticket.setExitTime(settlementTime);
        ticket.setPaidAmount(previousPaidAmount + totalDue);

        String paymentId = "PAY-LOST-" + paymentSequence.getAndIncrement();
        PaymentRecord record =
                new PaymentRecord(
                        paymentId,
                        ticket.getTicketId(),
                        ticket.getLicensePlate(),
                        ticket.getVehicleType(),
                        paymentMethod,
                        totalDue,
                        amountPaid,
                        changeAmount,
                        LOST_TICKET_PENALTY,
                        settlementTime);

        boolean ticketSaved = false;
        boolean paymentSaved = false;
        try {
            ticketRepository.save(ticket);
            ticketSaved = true;

            paymentRepository.save(record);
            paymentSaved = true;

            spotService.releaseSpot(ticket.getSpotId());
            return record;
        } catch (RuntimeException ex) {
            ticket.setStatus(previousStatus);
            ticket.setPaidTime(previousPaidTime);
            ticket.setExitTime(previousExitTime);
            ticket.setPaidAmount(previousPaidAmount);
            if (paymentSaved) {
                paymentRepository.remove(paymentId);
            }
            if (ticketSaved) {
                ticketRepository.save(ticket);
            }
            throw ex;
        }
    }

    /**
     * 將車牌加入黑名單並記錄未結清欠費金額。
     */
    public void addToBlacklist(String licensePlate, int unpaidAmount) {
        String normalizedPlate = normalizeRequiredPlate(licensePlate);
        blacklistRepository.add(normalizedPlate, unpaidAmount);
    }

    public boolean removeFromBlacklist(String licensePlate) {
        String normalizedPlate = normalizeRequiredPlate(licensePlate);
        return blacklistRepository.remove(normalizedPlate);
    }

    public boolean isBlacklisted(String licensePlate) {
        if (licensePlate == null || licensePlate.isBlank()) {
            return false;
        }
        return blacklistRepository.isBlacklisted(licensePlate.trim().toUpperCase(Locale.ROOT));
    }

    public int getUnpaidAmount(String licensePlate) {
        if (licensePlate == null || licensePlate.isBlank()) {
            return 0;
        }
        return blacklistRepository.getUnpaidAmount(licensePlate.trim().toUpperCase(Locale.ROOT));
    }

    /**
     * 補繳黑名單欠費；全額清償後移出黑名單並回傳找零，部分清償則扣減剩餘欠費。
     */
    public int settleBlacklistBalance(String licensePlate, int paymentAmount) {
        if (paymentAmount <= 0) {
            throw new IllegalArgumentException("paymentAmount must be positive");
        }
        String normalizedPlate = normalizeRequiredPlate(licensePlate);
        if (!blacklistRepository.isBlacklisted(normalizedPlate)) {
            throw new IllegalStateException("Vehicle is not blacklisted: " + normalizedPlate);
        }
        int unpaid = blacklistRepository.getUnpaidAmount(normalizedPlate);
        if (paymentAmount >= unpaid) {
            blacklistRepository.remove(normalizedPlate);
            return paymentAmount - unpaid;
        }
        blacklistRepository.add(normalizedPlate, unpaid - paymentAmount);
        return 0;
    }

    private Ticket findLostOrParkedTicketOrThrow(String normalizedPlate) {
        Optional<Ticket> lost =
                ticketRepository.findByLicensePlateAndStatus(normalizedPlate, TicketStatus.LOST);
        if (lost.isPresent()) {
            return lost.get();
        }
        return ticketRepository
                .findByLicensePlateAndStatus(normalizedPlate, TicketStatus.PARKED)
                .orElseThrow(
                        () ->
                                new IllegalStateException(
                                        "No active or lost ticket found for license plate: "
                                                + normalizedPlate));
    }

    private String normalizeRequiredPlate(String licensePlate) {
        if (licensePlate == null || licensePlate.isBlank()) {
            throw new IllegalArgumentException("License plate must not be blank");
        }
        return licensePlate.trim().toUpperCase(Locale.ROOT);
    }
}
