package com.parking.repository;

import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 停車票券記憶體儲存庫，支援依票券編號與車牌查詢未結案票券。
 */
public class TicketRepository {
    private static final Set<TicketStatus> ACTIVE_STATUSES =
            EnumSet.of(TicketStatus.PARKED, TicketStatus.PAID, TicketStatus.OVERSTAY);

    private final Map<String, Ticket> tickets = new LinkedHashMap<>();

    public void save(Ticket ticket) {
        Objects.requireNonNull(ticket, "ticket must not be null");
        tickets.put(ticket.getTicketId(), ticket);
    }

    public Optional<Ticket> findById(String ticketId) {
        if (ticketId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(tickets.get(ticketId));
    }

    /**
     * 依車牌查詢目前尚未離場結案（PARKED、PAID 或 OVERSTAY）的票券。
     */
    public Optional<Ticket> findActiveByLicensePlate(String licensePlate) {
        if (licensePlate == null) {
            return Optional.empty();
        }
        for (Ticket ticket : tickets.values()) {
            if (licensePlate.equals(ticket.getLicensePlate())
                    && ACTIVE_STATUSES.contains(ticket.getStatus())) {
                return Optional.of(ticket);
            }
        }
        return Optional.empty();
    }

    public Optional<Ticket> findByLicensePlateAndStatus(String licensePlate, TicketStatus status) {
        if (licensePlate == null || status == null) {
            return Optional.empty();
        }
        for (Ticket ticket : tickets.values()) {
            if (licensePlate.equals(ticket.getLicensePlate()) && ticket.getStatus() == status) {
                return Optional.of(ticket);
            }
        }
        return Optional.empty();
    }

    public List<Ticket> findAll() {
        return new ArrayList<>(tickets.values());
    }

    public void clear() {
        tickets.clear();
    }
}
