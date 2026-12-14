package com.parking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.parking.model.ParkingSpot;
import com.parking.model.SpotType;
import com.parking.model.Ticket;
import com.parking.model.TicketStatus;
import com.parking.model.VehicleType;
import com.parking.repository.BlacklistRepository;
import com.parking.repository.SpotRepository;
import com.parking.repository.TicketRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * EntryService 單元測試，依等價類與邊界值驗證車牌格式、黑名單攔截、重複入場與票券核發。
 */
class EntryServiceTest {
    private SpotService spotService;
    private TicketRepository ticketRepository;
    private BlacklistRepository blacklistRepository;
    private EntryService entryService;

    @BeforeEach
    void setUp() {
        SpotRepository spotRepository = new SpotRepository();
        spotService = new SpotService(spotRepository);
        spotService.registerSpot(new ParkingSpot("R-01", SpotType.REGULAR));
        spotService.registerSpot(new ParkingSpot("R-02", SpotType.REGULAR));
        spotService.registerSpot(new ParkingSpot("M-01", SpotType.MOTORCYCLE));
        spotService.registerSpot(new ParkingSpot("A-01", SpotType.ACCESSIBLE));

        ticketRepository = new TicketRepository();
        blacklistRepository = new BlacklistRepository();
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-11T01:00:00Z"), ZoneId.of("Asia/Taipei"));
        entryService = new EntryService(spotService, ticketRepository, blacklistRepository, fixedClock);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = { "   ", "A-1", "AB1", "ABCDE-12345", "ABC@123", "ABC 123", "-ABC1", "ABC1-", "AB--12" })
    void enterRejectsInvalidLicensePlates(String invalidPlate) {
        LocalDateTime entryTime = LocalDateTime.of(2026, 12, 11, 9, 0);
        assertThrows(
                IllegalArgumentException.class,
                () -> entryService.enter(invalidPlate, VehicleType.CAR, entryTime));
        assertEquals(2, spotService.getAvailableCount(SpotType.REGULAR));
    }

    @ParameterizedTest
    @ValueSource(strings = { "AB12", "abc-1234", " 1234-AB ", "ABCDE12345" })
    void enterAcceptsValidBoundaryLicensePlatesAndNormalizes(String validPlate) {
        LocalDateTime entryTime = LocalDateTime.of(2026, 12, 11, 9, 0);
        Ticket ticket = entryService.enter(validPlate, VehicleType.CAR, entryTime);

        assertNotNull(ticket.getTicketId());
        assertEquals(validPlate.trim().toUpperCase(), ticket.getLicensePlate());
        assertEquals(TicketStatus.PARKED, ticket.getStatus());
        assertEquals(entryTime, ticket.getEntryTime());
        assertTrue(ticketRepository.findById(ticket.getTicketId()).isPresent());
        // Release spot so next parameterized case has available spot
        ticket.setStatus(TicketStatus.EXITED);
        spotService.releaseSpot(ticket.getSpotId());
    }

    @Test
    void enterRejectsBlacklistedVehicleAndDoesNotAllocateSpot() {
        blacklistRepository.add("BAD-999", 500);
        LocalDateTime entryTime = LocalDateTime.of(2026, 12, 11, 9, 0);

        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> entryService.enter("bad-999", VehicleType.CAR, entryTime));

        assertTrue(ex.getMessage().contains("500"));
        assertEquals(2, spotService.getAvailableCount(SpotType.REGULAR));
    }

    @Test
    void enterRejectsDuplicateActiveEntryAcrossActiveStatuses() {
        LocalDateTime entryTime = LocalDateTime.of(2026, 12, 11, 9, 0);
        Ticket first = entryService.enter("ABC-1234", VehicleType.CAR, entryTime);

        assertThrows(
                IllegalStateException.class,
                () -> entryService.enter("ABC-1234", VehicleType.CAR, entryTime.plusMinutes(5)));

        first.setStatus(TicketStatus.PAID);
        assertThrows(
                IllegalStateException.class,
                () -> entryService.enter("ABC-1234", VehicleType.CAR, entryTime.plusMinutes(10)));

        first.setStatus(TicketStatus.OVERSTAY);
        assertThrows(
                IllegalStateException.class,
                () -> entryService.enter("ABC-1234", VehicleType.CAR, entryTime.plusMinutes(30)));
    }

    @Test
    void enterAllowsReEntryAfterPreviousTicketExited() {
        LocalDateTime entryTime = LocalDateTime.of(2026, 12, 11, 9, 0);
        Ticket first = entryService.enter("ABC-1234", VehicleType.CAR, entryTime);
        first.setStatus(TicketStatus.EXITED);
        spotService.releaseSpot(first.getSpotId());

        Ticket second = entryService.enter("ABC-1234", VehicleType.CAR, entryTime.plusHours(3));
        assertEquals(TicketStatus.PARKED, second.getStatus());
        assertEquals(1, spotService.getAvailableCount(SpotType.REGULAR));
    }

    @Test
    void enterSupportsDefaultClockAndAccessibleSpotAllocation() {
        Ticket accessibleTicket = entryService.enter("ACC-0001", VehicleType.CAR, LocalDateTime.of(2026, 12, 11, 9, 0),
                true);
        assertEquals("A-01", accessibleTicket.getSpotId());
        assertEquals(0, spotService.getAvailableCount(SpotType.ACCESSIBLE));

        Ticket clockTicket = entryService.enter("MOTO-01", VehicleType.MOTORCYCLE);
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), clockTicket.getEntryTime());
        assertEquals("M-01", clockTicket.getSpotId());
    }

    // 1. 測試身障車位已滿時的行為（是否拋出例外且不產生孤兒票券）
    @Test
    void enterThrowsWhenAccessibleSpotIsFull() {
        LocalDateTime entryTime = LocalDateTime.of(2026, 12, 11, 9, 0);
        entryService.enter("ACC-0001", VehicleType.CAR, entryTime, true);

        assertThrows(
                IllegalStateException.class,
                () -> entryService.enter("ACC-0002", VehicleType.CAR, entryTime.plusMinutes(5), true));
        assertTrue(ticketRepository.findActiveByLicensePlate("ACC-0002").isEmpty());
    }

    // 2. 測試黑名單與重複入場的邊界：若同一車牌大小寫混雜且已在場內，是否也能正確攔截
    @Test
    void enterRejectsDuplicateActiveEntryWithMixedCaseAndWhitespace() {
        LocalDateTime entryTime = LocalDateTime.of(2026, 12, 11, 9, 0);
        entryService.enter("ABC-1234", VehicleType.CAR, entryTime);

        assertThrows(
                IllegalStateException.class,
                () -> entryService.enter("  abc-1234  ", VehicleType.CAR, entryTime.plusMinutes(5)));
    }
}
