package com.order_processing_system.service;

import com.order_processing_system.entity.IdempotencyRecord;
import com.order_processing_system.repository.IdempotencyRecordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;

    public IdempotencyRecord claimKey(
            String key,
            String fingerprint) {

        repository.insertIfAbsent(key, fingerprint);

        return repository.findByKeyForUpdate(key)
                .orElseThrow(() ->
                        new IllegalStateException(
                                "Idempotency record not found"));
    }
}