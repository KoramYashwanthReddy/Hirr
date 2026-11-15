package com.hyrrapp.modules.customersuccess.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "cs_adoption_signals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdoptionSignalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "signal_id", nullable = false, unique = true, length = 64)
    private String signalId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "signal_key", nullable = false, length = 64)
    private String signalKey;

    @Column(name = "signal_category", nullable = false, length = 64)
    private String signalCategory;

    @Column(name = "source", nullable = false, length = 64)
    @Builder.Default
    private String source = "AUTHORITATIVE_PERSISTED";

    @Column(name = "value_numeric", nullable = false)
    @Builder.Default
    private Double valueNumeric = 1.0;

    @Column(name = "metadata_json", columnDefinition = "TEXT")
    private String metadataJson;

    @Column(name = "occurred_at", nullable = false)
    @Builder.Default
    private LocalDateTime occurredAt = LocalDateTime.now();

    @Column(name = "ingested_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime ingestedAt = LocalDateTime.now();

    @Column(name = "idempotency_key", unique = true, length = 128)
    private String idempotencyKey;
}

