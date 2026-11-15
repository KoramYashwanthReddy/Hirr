package com.hyrrapp.common.processing.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "app_processing_consumer_inbox", uniqueConstraints = {
        @UniqueConstraint(name = "uq_proc_consumer_event", columnNames = {"consumer_id", "event_id", "handler_name"})
})
public class ProcessingConsumerInboxEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consumer_id", nullable = false, length = 100)
    private String consumerId;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "handler_name", nullable = false, length = 100)
    private String handlerName;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PROCESSING"; // PROCESSING, COMPLETED, FAILED

    @Column(name = "response_hash", length = 64)
    private String responseHash;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "processed_at")
    private Instant processedAt;
}

