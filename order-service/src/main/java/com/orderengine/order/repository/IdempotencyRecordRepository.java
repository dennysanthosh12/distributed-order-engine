package com.orderengine.order.repository;

import com.orderengine.order.model.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IdempotencyRecordRepository
        extends JpaRepository<IdempotencyRecord, IdempotencyRecord.IdempotencyRecordId> {

    Optional<IdempotencyRecord> findByPrincipalIdAndIdempotencyKey(String principalId, String idempotencyKey);
}
