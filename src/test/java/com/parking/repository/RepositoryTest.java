package com.parking.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import com.parking.model.VehicleType;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/**
 * 記憶體儲存庫（TicketRepository、BlacklistRepository）單元測試。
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
}
