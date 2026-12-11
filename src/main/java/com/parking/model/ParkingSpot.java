package com.parking.model;

import java.util.Objects;

/**
 * 停車場車位領域模型，封裝車位編號、類型與即時狀態。
 */
public class ParkingSpot {
    private final String spotId;
    private final SpotType spotType;
    private SpotStatus status;

    public ParkingSpot(String spotId, SpotType spotType) {
        this(spotId, spotType, SpotStatus.AVAILABLE);
    }

    public ParkingSpot(String spotId, SpotType spotType, SpotStatus status) {
        this.spotId = Objects.requireNonNull(spotId, "spotId must not be null");
        this.spotType = Objects.requireNonNull(spotType, "spotType must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
    }

    public String getSpotId() {
        return spotId;
    }

    public SpotType getSpotType() {
        return spotType;
    }

    public SpotStatus getStatus() {
        return status;
    }

    public void setStatus(SpotStatus status) {
        this.status = Objects.requireNonNull(status, "status must not be null");
    }
}
