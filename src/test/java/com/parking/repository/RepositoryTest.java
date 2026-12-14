package com.parking.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.parking.model.Membership;
import com.parking.model.ParkingSpot;
import com.parking.model.PaymentMethod;
import com.parking.model.PaymentRecord;
import com.parking.model.SpotType;
import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import com.parking.model.VehicleType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 記憶體儲存庫（TicketRepository、BlacklistRepository、MemberRepository、PaymentRepository、SpotRepository）單元測試。
 */
class RepositoryTest {

    @Test
    void ticketRepositoryFindsActiveTicketAcrossActiveStatuses() {
        TicketRepository repo = new TicketRepository();
        LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
        Ticket parked = new Ticket("T-1", "ABC-1234", VehicleType.CAR, "R-01", entry);
        repo.save(parked);

        assertTrue(repo.findActiveByLicensePlate("ABC-1234").isPresent());

        parked.setStatus(TicketStatus.PAID);
        assertTrue(repo.findActiveByLicensePlate("ABC-1234").isPresent());

        parked.setStatus(TicketStatus.OVERSTAY);
        assertTrue(repo.findActiveByLicensePlate("ABC-1234").isPresent());

        parked.setStatus(TicketStatus.EXITED);
        assertFalse(repo.findActiveByLicensePlate("ABC-1234").isPresent());
    }

    @Test
    void blacklistRepositoryTracksAndRemovesBlacklistedPlates() {
        BlacklistRepository repo = new BlacklistRepository();
        repo.add("BAD-999", 300);

        assertTrue(repo.isBlacklisted("BAD-999"));
        assertEquals(300, repo.getUnpaidAmount("BAD-999"));

        assertTrue(repo.remove("BAD-999"));
        assertFalse(repo.isBlacklisted("BAD-999"));
        assertEquals(0, repo.getUnpaidAmount("BAD-999"));
        assertFalse(repo.remove("BAD-999"));
    }

    @Test
    void blacklistRepositoryRejectsNegativeUnpaidAmount() {
        BlacklistRepository repo = new BlacklistRepository();
        assertThrows(IllegalArgumentException.class, () -> repo.add("BAD-001", -1));
    }

    @Test
    void blacklistRepositoryHandlesNullPlateInputs() {
        BlacklistRepository repo = new BlacklistRepository();
        assertFalse(repo.isBlacklisted(null));
        assertEquals(0, repo.getUnpaidAmount(null));
        assertFalse(repo.remove(null));
    }

    @Test
    void ticketRepositoryHandlesNullAndMismatchedStatusQueries() {
        TicketRepository repo = new TicketRepository();
        LocalDateTime entry = LocalDateTime.of(2026, 12, 11, 9, 0);
        Ticket ticket = new Ticket("T-1", "ABC-1234", VehicleType.CAR, "R-01", entry);
        repo.save(ticket);

        assertFalse(repo.findById(null).isPresent());
        assertTrue(repo.findById("T-1").isPresent());
        assertFalse(repo.findActiveByLicensePlate(null).isPresent());
        assertFalse(repo.findByLicensePlateAndStatus(null, TicketStatus.PARKED).isPresent());
        assertFalse(repo.findByLicensePlateAndStatus("ABC-1234", null).isPresent());
        assertFalse(repo.findByLicensePlateAndStatus("ABC-1234", TicketStatus.PAID).isPresent());
        assertFalse(repo.findByLicensePlateAndStatus("XYZ-9999", TicketStatus.PARKED).isPresent());
        assertTrue(repo.findByLicensePlateAndStatus("ABC-1234", TicketStatus.PARKED).isPresent());
    }

    @Test
    void memberRepositoryHandlesNullLookupAndRemoval() {
        MemberRepository repo = new MemberRepository();
        Membership membership = new Membership(
                "M-1",
                "abc-1234",
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31));
        repo.save(membership);

        assertFalse(repo.findByLicensePlate(null).isPresent());
        assertTrue(repo.findByLicensePlate(" ABC-1234 ").isPresent());
        assertFalse(repo.remove(null));
        assertFalse(repo.remove("NON-EXISTENT"));
        assertTrue(repo.remove("abc-1234"));
        assertFalse(repo.findByLicensePlate("ABC-1234").isPresent());
    }

    @Test
    void paymentRepositoryHandlesFindAndRemoveBranches() {
        PaymentRepository repo = new PaymentRepository();
        LocalDateTime now = LocalDateTime.of(2026, 12, 11, 10, 0);
        PaymentRecord r1 = new PaymentRecord(
                "P-1", "T-1", "ABC-1234", VehicleType.CAR, PaymentMethod.CASH, 40, 50, 10, 0, now);
        PaymentRecord r2 = new PaymentRecord(
                "P-2", "T-2", "XYZ-9999", VehicleType.CAR, PaymentMethod.ELECTRONIC, 80, 80, 0, 0, now);
        repo.save(r1);
        repo.save(r2);

        assertFalse(repo.findById(null).isPresent());
        assertFalse(repo.findById("P-999").isPresent());
        assertTrue(repo.findById("P-1").isPresent());

        assertTrue(repo.findByTicketId(null).isEmpty());
        List<PaymentRecord> matched = repo.findByTicketId("T-1");
        assertEquals(1, matched.size());
        assertEquals("P-1", matched.get(0).getPaymentId());

        assertFalse(repo.remove(null));
        assertFalse(repo.remove("P-999"));
        assertTrue(repo.remove("P-1"));
        assertFalse(repo.findById("P-1").isPresent());
    }

    @Test
    void spotRepositoryHandlesNullIdLookup() {
        SpotRepository repo = new SpotRepository();
        repo.save(new ParkingSpot("R-01", SpotType.REGULAR));

        assertFalse(repo.findById(null).isPresent());
        assertTrue(repo.findById("R-01").isPresent());
    }
}
