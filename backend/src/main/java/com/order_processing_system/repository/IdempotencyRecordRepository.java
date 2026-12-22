package com.order_processing_system.repository;

import com.order_processing_system.entity.IdempotencyRecord;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import java.util.Optional;

public interface IdempotencyRecordRepository
        extends JpaRepository<IdempotencyRecord, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
           SELECT r FROM IdempotencyRecord r
           WHERE r.idempotencyKey = :key
           """)
    Optional<IdempotencyRecord> findByKeyForUpdate(
            @Param("key") String key);

    @Modifying
    @Query(value = """
        INSERT IGNORE INTO idempotency_records
        (idempotency_key, request_fingerprint, order_id)
        VALUES (:key, :fingerprint, NULL)
        """, nativeQuery = true)
    int insertIfAbsent(
            @Param("key") String key,
            @Param("fingerprint") String fingerprint);
}