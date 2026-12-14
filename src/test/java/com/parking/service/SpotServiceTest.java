package com.parking.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.parking.model.ParkingSpot;
import com.parking.model.SpotStatus;
import com.parking.model.SpotType;
import com.parking.model.VehicleType;
import com.parking.repository.SpotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * SpotService 單元測試，驗證車位分配、數量邊界與狀態轉換。
 */
class SpotServiceTest {
    private SpotRepository spotRepository;
    private SpotService spotService;

    @BeforeEach
    void setUp() {
        spotRepository = new SpotRepository();
        spotService = new SpotService(spotRepository);
        spotService.registerSpot(new ParkingSpot("R-01", SpotType.REGULAR));
        spotService.registerSpot(new ParkingSpot("R-02", SpotType.REGULAR));
        spotService.registerSpot(new ParkingSpot("M-01", SpotType.MOTORCYCLE));
        spotService.registerSpot(new ParkingSpot("E-01", SpotType.EV_CHARGING));
        spotService.registerSpot(new ParkingSpot("A-01", SpotType.ACCESSIBLE));
    }

    @Test
    void allocateSpotByVehicleTypeMarksOccupiedAndDecrementsAvailableCount() {
        ParkingSpot spot = spotService.allocateSpot(VehicleType.CAR);

        assertEquals("R-01", spot.getSpotId());
        assertEquals(SpotStatus.OCCUPIED, spot.getStatus());
        assertEquals(1, spotService.getAvailableCount(SpotType.REGULAR));
        assertEquals(1, spotService.getOccupiedCount(SpotType.REGULAR));
    }

    @Test
    void allocateSpotSupportsMotorcycleEvAndAccessibleTypes() {
        ParkingSpot moto = spotService.allocateSpot(VehicleType.MOTORCYCLE);
        ParkingSpot ev = spotService.allocateSpot(VehicleType.ELECTRIC_CAR);
        ParkingSpot accessible = spotService.allocateSpot(SpotType.ACCESSIBLE);

        assertEquals(SpotType.MOTORCYCLE, moto.getSpotType());
        assertEquals(SpotType.EV_CHARGING, ev.getSpotType());
        assertEquals(SpotType.ACCESSIBLE, accessible.getSpotType());
        assertEquals(0, spotService.getAvailableCount(SpotType.MOTORCYCLE));
        assertEquals(0, spotService.getAvailableCount(SpotType.EV_CHARGING));
        assertEquals(0, spotService.getAvailableCount(SpotType.ACCESSIBLE));
    }

    @Test
    void allocateSpotThrowsWhenNoAvailableSpot() {
        spotService.allocateSpot(VehicleType.ELECTRIC_CAR);

        assertThrows(IllegalStateException.class, () -> spotService.allocateSpot(VehicleType.ELECTRIC_CAR));
        assertEquals(0, spotService.getAvailableCount(SpotType.EV_CHARGING));
        assertEquals(1, spotService.getOccupiedCount(SpotType.EV_CHARGING));
    }

    @Test
    void releaseSpotRestoresAvailableStatusAndIncrementsCount() {
        ParkingSpot spot = spotService.allocateSpot(VehicleType.CAR);

        spotService.releaseSpot(spot.getSpotId());

        assertEquals(SpotStatus.AVAILABLE, spot.getStatus());
        assertEquals(2, spotService.getAvailableCount(SpotType.REGULAR));
        assertEquals(0, spotService.getOccupiedCount(SpotType.REGULAR));
    }

    @Test
    void releaseAlreadyAvailableSpotThrowsAndKeepsCountsUnchanged() {
        assertThrows(IllegalStateException.class, () -> spotService.releaseSpot("R-01"));
        assertEquals(2, spotService.getAvailableCount(SpotType.REGULAR));
        assertEquals(0, spotService.getOccupiedCount(SpotType.REGULAR));
    }

    @Test
    void setMaintenanceTogglesAvailableSpotAndPreventsAllocation() {
        spotService.setMaintenance("E-01", true);

        assertEquals(0, spotService.getAvailableCount(SpotType.EV_CHARGING));
        assertEquals(0, spotService.getTotalNonMaintenanceCount(SpotType.EV_CHARGING));
        assertThrows(IllegalStateException.class, () -> spotService.allocateSpot(VehicleType.ELECTRIC_CAR));

        spotService.setMaintenance("E-01", false);
        assertEquals(1, spotService.getAvailableCount(SpotType.EV_CHARGING));
        assertEquals(1, spotService.getTotalNonMaintenanceCount(SpotType.EV_CHARGING));
    }

    @Test
    void setMaintenanceOnOccupiedSpotThrowsAndKeepsOccupied() {
        ParkingSpot spot = spotService.allocateSpot(VehicleType.MOTORCYCLE);

        assertThrows(IllegalStateException.class, () -> spotService.setMaintenance(spot.getSpotId(), true));
        assertEquals(SpotStatus.OCCUPIED, spot.getStatus());
    }

    @Test
    void invalidMaintenanceTransitionsAndUnknownSpotThrow() {
        assertThrows(IllegalStateException.class, () -> spotService.setMaintenance("R-01", false));
        spotService.setMaintenance("R-01", true);
        assertThrows(IllegalStateException.class, () -> spotService.setMaintenance("R-01", true));
        assertThrows(IllegalArgumentException.class, () -> spotService.releaseSpot("UNKNOWN"));
    }

    @Test
    void releaseMaintenanceSpotThrowsAndKeepsMaintenanceStatus() {
        spotService.setMaintenance("R-01", true);

        assertThrows(IllegalStateException.class, () -> spotService.releaseSpot("R-01"));
        assertEquals(1, spotService.getAvailableCount(SpotType.REGULAR));
        assertEquals(1, spotService.getTotalNonMaintenanceCount(SpotType.REGULAR));
    }
}
