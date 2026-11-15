package com.hyrrapp.modules.support.integration.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "support_external_integrations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExternalIntegrationEntity {

    @Id
    @Column(name = "integration_id", length = 64)
    private String integrationId;

    @Column(name = "integration_key", length = 100, nullable = false, unique = true)
    private String integrationKey;

    @Column(name = "name", length = 255, nullable = false)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "integration_type", length = 32, nullable = false)
    private String integrationType; // OUTBOUND_WEBHOOK, INBOUND_WEBHOOK, BIDIRECTIONAL

    @Column(name = "owner_type", length = 32, nullable = false)
    private String ownerType; // COMPANY, PLATFORM

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // DRAFT, ACTIVE, SUSPENDED, DEGRADED, REVOKED, ARCHIVED

    @Column(name = "secret_hash", length = 128, nullable = false)
    private String secretHash;

    @Column(name = "signing_secret_masked", length = 64, nullable = false)
    private String signingSecretMasked;

    @Column(name = "contract_versions", length = 64, nullable = false)
    private String contractVersions;

    @Column(name = "rate_limit_per_minute", nullable = false)
    private Integer rateLimitPerMinute;

    @Column(name = "last_successful_delivery_at")
    private Instant lastSuccessfulDeliveryAt;

    @Column(name = "last_failed_delivery_at")
    private Instant lastFailedDeliveryAt;

    @Column(name = "consecutive_failures", nullable = false)
    private Integer consecutiveFailures;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by", length = 100)
    private String revokedBy;

    @Column(name = "revocation_reason", length = 255)
    private String revocationReason;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (status == null) status = "ACTIVE";
        if (integrationType == null) integrationType = "OUTBOUND_WEBHOOK";
        if (ownerType == null) ownerType = "COMPANY";
        if (contractVersions == null) contractVersions = "1.0";
        if (rateLimitPerMinute == null) rateLimitPerMinute = 120;
        if (consecutiveFailures == null) consecutiveFailures = 0;
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

