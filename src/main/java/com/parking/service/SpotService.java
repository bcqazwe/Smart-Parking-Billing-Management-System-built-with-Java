package com.parking.service;

import com.parking.model.ParkingSpot;
import com.parking.model.SpotStatus;
import com.parking.model.SpotType;
import com.parking.model.VehicleType;
import com.parking.repository.SpotRepository;
import java.util.List;
import java.util.Objects;

/**
 * 車位管理服務，負責車位分配、離場釋放、維護狀態切換與各區車位數量查詢。
 */
public class SpotService {
    private final SpotRepository spotRepository;

    public SpotService(SpotRepository spotRepository) {
        this.spotRepository = Objects.requireNonNull(spotRepository, "spotRepository must not be null");
    }

    public void registerSpot(ParkingSpot spot) {
        spotRepository.save(spot);
    }

    /**
     * 依車種分配對應類型的空閒車位，分配後將車位標記為佔用。
     */
    public ParkingSpot allocateSpot(VehicleType vehicleType) {
        Objects.requireNonNull(vehicleType, "vehicleType must not be null");
        SpotType targetType = mapVehicleTypeToSpotType(vehicleType);
        return allocateSpot(targetType);
    }

    /**
     * 依指定車位類型分配空閒車位（例如身障優先車位），無空位時拋出例外。
     */
    public ParkingSpot allocateSpot(SpotType spotType) {
        Objects.requireNonNull(spotType, "spotType must not be null");
        List<ParkingSpot> availableSpots =
                spotRepository.findByTypeAndStatus(spotType, SpotStatus.AVAILABLE);
        if (availableSpots.isEmpty()) {
            throw new IllegalStateException("No available spot for type: " + spotType);
        }
        ParkingSpot spot = availableSpots.get(0);
        spot.setStatus(SpotStatus.OCCUPIED);
        spotRepository.save(spot);
        return spot;
    }

    /**
     * 釋放佔用中的車位並恢復為空閒；若車位非佔用狀態則拒絕操作。
     */
    public void releaseSpot(String spotId) {
        ParkingSpot spot = getSpotOrThrow(spotId);
        if (spot.getStatus() != SpotStatus.OCCUPIED) {
            throw new IllegalStateException("Cannot release spot that is not occupied: " + spotId);
        }
        spot.setStatus(SpotStatus.AVAILABLE);
        spotRepository.save(spot);
    }

    /**
     * 切換車位維護狀態；佔用中的車位不可設為維護中，維護中的車位不可重複設為維護。
     */
    public void setMaintenance(String spotId, boolean maintenance) {
        ParkingSpot spot = getSpotOrThrow(spotId);
        if (maintenance) {
            if (spot.getStatus() == SpotStatus.OCCUPIED) {
                throw new IllegalStateException("Cannot set occupied spot to maintenance: " + spotId);
            }
            if (spot.getStatus() == SpotStatus.MAINTENANCE) {
                throw new IllegalStateException("Spot is already in maintenance: " + spotId);
            }
            spot.setStatus(SpotStatus.MAINTENANCE);
        } else {
            if (spot.getStatus() != SpotStatus.MAINTENANCE) {
                throw new IllegalStateException("Spot is not in maintenance: " + spotId);
            }
            spot.setStatus(SpotStatus.AVAILABLE);
        }
        spotRepository.save(spot);
    }

    public int getAvailableCount(SpotType spotType) {
        return spotRepository.findByTypeAndStatus(spotType, SpotStatus.AVAILABLE).size();
    }

    public int getOccupiedCount(SpotType spotType) {
        return spotRepository.findByTypeAndStatus(spotType, SpotStatus.OCCUPIED).size();
    }

    public int getTotalNonMaintenanceCount(SpotType spotType) {
        int total = 0;
        for (ParkingSpot spot : spotRepository.findByType(spotType)) {
            if (spot.getStatus() != SpotStatus.MAINTENANCE) {
                total++;
            }
        }
        return total;
    }

    public List<ParkingSpot> getAllSpots() {
        return spotRepository.findAll();
    }

    private ParkingSpot getSpotOrThrow(String spotId) {
        Objects.requireNonNull(spotId, "spotId must not be null");
        return spotRepository
                .findById(spotId)
                .orElseThrow(() -> new IllegalArgumentException("Spot not found: " + spotId));
    }

    private SpotType mapVehicleTypeToSpotType(VehicleType vehicleType) {
        return switch (vehicleType) {
            case CAR -> SpotType.REGULAR;
            case MOTORCYCLE -> SpotType.MOTORCYCLE;
            case ELECTRIC_CAR -> SpotType.EV_CHARGING;
        };
    }
}
