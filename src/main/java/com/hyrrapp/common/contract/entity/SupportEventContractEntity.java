package com.hyrrapp.common.contract.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_event_contracts")
public class SupportEventContractEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_id", nullable = false, unique = true, length = 64)
    private String contractId;

    @Column(name = "event_code", nullable = false, length = 64)
    private String eventCode;

    @Column(name = "event_name", nullable = false, length = 128)
    private String eventName;

    @Column(name = "event_type", nullable = false, length = 128)
    private String eventType;

    @Column(name = "contract_version", nullable = false, length = 32)
    private String contractVersion;

    @Column(name = "producer_service", nullable = false, length = 128)
    private String producerService;

    @Column(name = "consumer_services", columnDefinition = "TEXT")
    private String consumerServices;

    @Column(name = "topic_channel", nullable = false, length = 128)
    private String topicChannel;

    @Column(name = "idempotency_key_field", nullable = false, length = 64)
    private String idempotencyKeyField;

    @Column(name = "envelope_standard", nullable = false, length = 64)
    private String envelopeStandard;

    @Column(name = "schema_definition", nullable = false, columnDefinition = "TEXT")
    private String schemaDefinition;

    @Column(name = "status", nullable = false, length = 32)
    private String status;

    @Column(name = "compatibility_mode", nullable = false, length = 64)
    private String compatibilityMode;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = OffsetDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now();
        }
        if (status == null) {
            status = "ACTIVE";
        }
        if (idempotencyKeyField == null) {
            idempotencyKeyField = "idempotencyKey";
        }
        if (envelopeStandard == null) {
            envelopeStandard = "CLOUDEVENTS_1_0";
        }
        if (compatibilityMode == null) {
            compatibilityMode = "BACKWARD_ADDITIVE";
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = OffsetDateTime.now();
    }
}

