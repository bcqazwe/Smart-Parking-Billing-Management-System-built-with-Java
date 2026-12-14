package com.parking.repository;

import com.parking.model.Membership;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 月租會員記憶體儲存庫，依車牌管理會員資料與有效期間。
 */
public class MemberRepository {
    private final Map<String, Membership> membersByPlate = new LinkedHashMap<>();

    public void save(Membership membership) {
        Objects.requireNonNull(membership, "membership must not be null");
        membersByPlate.put(membership.getLicensePlate(), membership);
    }

    public Optional<Membership> findByLicensePlate(String licensePlate) {
        if (licensePlate == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(membersByPlate.get(licensePlate));
    }

    public boolean remove(String licensePlate) {
        if (licensePlate == null) {
            return false;
        }
        return membersByPlate.remove(licensePlate) != null;
    }

    public Map<String, Membership> findAll() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(membersByPlate));
    }

    public void clear() {
        membersByPlate.clear();
    }
}
