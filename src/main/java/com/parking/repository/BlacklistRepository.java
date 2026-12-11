package com.parking.repository;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 黑名單與欠費車輛記憶體儲存庫，記錄遭列管車牌與未結清欠費金額。
 */
public class BlacklistRepository {
    private final Map<String, Integer> blacklistedPlates = new LinkedHashMap<>();

    public void add(String licensePlate, int unpaidAmount) {
        Objects.requireNonNull(licensePlate, "licensePlate must not be null");
        if (unpaidAmount < 0) {
            throw new IllegalArgumentException("unpaidAmount must not be negative");
        }
        blacklistedPlates.put(licensePlate, unpaidAmount);
    }

    public void add(String licensePlate) {
        add(licensePlate, 0);
    }

    public boolean remove(String licensePlate) {
        if (licensePlate == null) {
            return false;
        }
        return blacklistedPlates.remove(licensePlate) != null;
    }

    public boolean isBlacklisted(String licensePlate) {
        if (licensePlate == null) {
            return false;
        }
        return blacklistedPlates.containsKey(licensePlate);
    }

    public int getUnpaidAmount(String licensePlate) {
        if (licensePlate == null) {
            return 0;
        }
        return blacklistedPlates.getOrDefault(licensePlate, 0);
    }

    public Map<String, Integer> findAll() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(blacklistedPlates));
    }

    public void clear() {
        blacklistedPlates.clear();
    }
}
