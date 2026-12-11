package com.parking.service;

import com.parking.model.ParkingSpot;
import com.parking.model.SpotType;
import com.parking.model.Ticket;
import com.parking.model.VehicleType;
import com.parking.repository.BlacklistRepository;
import com.parking.repository.TicketRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * 車輛入場服務，負責車牌格式驗證、黑名單攔截、重複入場防呆與入場票券核發。
 */
public class EntryService {
    private static final int MIN_PLATE_LENGTH = 4;
    private static final int MAX_PLATE_LENGTH = 10;
    private static final Pattern PLATE_PATTERN = Pattern.compile("^[A-Z0-9]+(-[A-Z0-9]+)?$");

    private final SpotService spotService;
    private final TicketRepository ticketRepository;
    private final BlacklistRepository blacklistRepository;
    private final Clock clock;
    private final AtomicInteger ticketSequence = new AtomicInteger(0);

    public EntryService(
            SpotService spotService,
            TicketRepository ticketRepository,
            BlacklistRepository blacklistRepository) {
        this(spotService, ticketRepository, blacklistRepository, Clock.systemDefaultZone());
    }

    public EntryService(
            SpotService spotService,
            TicketRepository ticketRepository,
            BlacklistRepository blacklistRepository,
            Clock clock) {
        this.spotService = Objects.requireNonNull(spotService, "spotService must not be null");
        this.ticketRepository =
                Objects.requireNonNull(ticketRepository, "ticketRepository must not be null");
        this.blacklistRepository =
                Objects.requireNonNull(blacklistRepository, "blacklistRepository must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * 驗證車牌格式（自動去除前後空白並轉大寫），不合法時拋出 IllegalArgumentException。
     */
    public String validateAndNormalizePlate(String licensePlate) {
        if (licensePlate == null || licensePlate.isBlank()) {
            throw new IllegalArgumentException("License plate must not be blank");
        }
        String normalized = licensePlate.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() < MIN_PLATE_LENGTH || normalized.length() > MAX_PLATE_LENGTH) {
            throw new IllegalArgumentException(
                    "License plate length must be between 4 and 10: " + normalized);
        }
        if (!PLATE_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid license plate format: " + normalized);
        }
        return normalized;
    }

    /**
     * 使用系統時鐘辦理車輛入場。
     */
    public Ticket enter(String licensePlate, VehicleType vehicleType) {
        return enter(licensePlate, vehicleType, LocalDateTime.now(clock), false);
    }

    /**
     * 指定入場時間辦理車輛入場（一般對應車位）。
     */
    public Ticket enter(String licensePlate, VehicleType vehicleType, LocalDateTime entryTime) {
        return enter(licensePlate, vehicleType, entryTime, false);
    }

    /**
     * 指定入場時間與是否申請身障優先車位辦理車輛入場。
     */
    public Ticket enter(
            String licensePlate,
            VehicleType vehicleType,
            LocalDateTime entryTime,
            boolean accessibleSpot) {
        Objects.requireNonNull(vehicleType, "vehicleType must not be null");
        Objects.requireNonNull(entryTime, "entryTime must not be null");

        String normalizedPlate = validateAndNormalizePlate(licensePlate);
        if (blacklistRepository.isBlacklisted(normalizedPlate)) {
            int unpaid = blacklistRepository.getUnpaidAmount(normalizedPlate);
            throw new IllegalStateException(
                    "Vehicle is blacklisted; please settle unpaid balance ("
                            + unpaid
                            + ") first: "
                            + normalizedPlate);
        }
        if (ticketRepository.findActiveByLicensePlate(normalizedPlate).isPresent()) {
            throw new IllegalStateException(
                    "Vehicle is already inside the parking lot: " + normalizedPlate);
        }

        ParkingSpot spot =
                accessibleSpot
                        ? spotService.allocateSpot(SpotType.ACCESSIBLE)
                        : spotService.allocateSpot(vehicleType);

        String ticketId = String.format("T-%04d", ticketSequence.incrementAndGet());
        Ticket ticket = new Ticket(ticketId, normalizedPlate, vehicleType, spot.getSpotId(), entryTime);
        ticketRepository.save(ticket);
        return ticket;
    }
}
