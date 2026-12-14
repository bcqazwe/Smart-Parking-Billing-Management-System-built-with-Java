package com.parking.repository;

import com.parking.model.PaymentRecord;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 繳費交易紀錄記憶體儲存庫，支援依交易編號與票券編號查詢。
 */
public class PaymentRepository {
    private final Map<String, PaymentRecord> records = new LinkedHashMap<>();

    public void save(PaymentRecord record) {
        Objects.requireNonNull(record, "record must not be null");
        records.put(record.getPaymentId(), record);
    }

    public Optional<PaymentRecord> findById(String paymentId) {
        if (paymentId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(records.get(paymentId));
    }

    public List<PaymentRecord> findByTicketId(String ticketId) {
        List<PaymentRecord> result = new ArrayList<>();
        if (ticketId == null) {
            return result;
        }
        for (PaymentRecord record : records.values()) {
            if (ticketId.equals(record.getTicketId())) {
                result.add(record);
            }
        }
        return result;
    }

    public List<PaymentRecord> findAll() {
        return new ArrayList<>(records.values());
    }

    public boolean remove(String paymentId) {
        if (paymentId == null) {
            return false;
        }
        return records.remove(paymentId) != null;
    }

    public void clear() {
        records.clear();
    }
}
