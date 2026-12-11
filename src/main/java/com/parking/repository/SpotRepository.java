package com.parking.repository;

import com.parking.model.ParkingSpot;
import com.parking.model.SpotStatus;
import com.parking.model.SpotType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 車位記憶體儲存庫，維護停車場內所有車位資料與查詢。
 */
public class SpotRepository {
    private final Map<String, ParkingSpot> spots = new LinkedHashMap<>();

    public void save(ParkingSpot spot) {
        Objects.requireNonNull(spot, "spot must not be null");
        spots.put(spot.getSpotId(), spot);
    }

    public Optional<ParkingSpot> findById(String spotId) {
        if (spotId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(spots.get(spotId));
    }

    public List<ParkingSpot> findAll() {
        return new ArrayList<>(spots.values());
    }

    public List<ParkingSpot> findByType(SpotType spotType) {
        Objects.requireNonNull(spotType, "spotType must not be null");
        List<ParkingSpot> result = new ArrayList<>();
        for (ParkingSpot spot : spots.values()) {
            if (spot.getSpotType() == spotType) {
                result.add(spot);
            }
        }
        return result;
    }

    public List<ParkingSpot> findByTypeAndStatus(SpotType spotType, SpotStatus status) {
        Objects.requireNonNull(spotType, "spotType must not be null");
        Objects.requireNonNull(status, "status must not be null");
        List<ParkingSpot> result = new ArrayList<>();
        for (ParkingSpot spot : spots.values()) {
            if (spot.getSpotType() == spotType && spot.getStatus() == status) {
                result.add(spot);
            }
        }
        return result;
    }

    public void clear() {
        spots.clear();
    }
}
