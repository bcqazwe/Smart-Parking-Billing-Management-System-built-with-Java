package com.parking.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * 月租會員（Membership）領域模型單元測試。
 */
class MembershipTest {

    @Test
    void constructorRejectsExpiryBeforeStartDate() {
        LocalDate start = LocalDate.of(2026, 12, 10);
        LocalDate expiry = LocalDate.of(2026, 12, 9);

        assertThrows(
                IllegalArgumentException.class,
                () -> new Membership("M-001", "ABC-1234", start, expiry));
    }

    @Test
    void isActiveOnRespectsStartAndExpiryBoundaries() {
        LocalDate start = LocalDate.of(2026, 12, 1);
        LocalDate expiry = LocalDate.of(2026, 12, 31);
        Membership membership = new Membership("M-001", "ABC-1234", start, expiry);

        assertEquals("M-001", membership.getMemberId());
        assertEquals("ABC-1234", membership.getLicensePlate());
        assertEquals(start, membership.getStartDate());
        assertEquals(expiry, membership.getExpiryDate());

        assertFalse(membership.isActiveOn(LocalDate.of(2026, 11, 30)));
        assertTrue(membership.isActiveOn(start));
        assertTrue(membership.isActiveOn(LocalDate.of(2026, 12, 15)));
        assertTrue(membership.isActiveOn(expiry));
        assertFalse(membership.isActiveOn(LocalDate.of(2027, 1, 1)));
    }
}
