package com.order_processing_system.entity;



import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "idempotency_records")
@Getter
@Setter
public class IdempotencyRecord {

    @Id
    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "request_fingerprint",
            nullable = false, length = 1000)
    private String requestFingerprint;

    @Column(name = "order_id")
    private Long orderId;
}
