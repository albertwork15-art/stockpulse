package com.stockpulse.repository;

import com.stockpulse.domain.OrderRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRecordRepository extends JpaRepository<OrderRecord, Long> {
    Optional<OrderRecord> findByIdempotencyKey(String idempotencyKey);

    List<OrderRecord> findTop30ByOrderByCreatedAtDesc();
}
