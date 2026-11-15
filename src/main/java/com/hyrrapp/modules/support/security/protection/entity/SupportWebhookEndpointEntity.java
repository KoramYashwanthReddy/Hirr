package com.hyrrapp.modules.support.security.protection.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

/**
 * Registered webhook destination with an encrypted secret payload and delivery integrity stats.
 */
@Entity
@Table(name = "support_security_webhook_endpoints", indexes = {
    @Index(name = "idx_sec_whk_ep_id", columnList = "endpoint_id"),
    @Index(name = "idx_sec_whk_ep_company", columnList = "company_id"),
    @Index(name = "idx_sec_whk_ep_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportWebhookEndpointEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "endpoint_id", nullable = false, unique = true, length = 64)
    private String endpointId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "endpoint_name", nullable = false, length = 128)
    private String endpointName;

    @Column(name = "target_url", nullable = false, length = 512)
    private String targetUrl;

    @Column(name = "secret_key_identifier", nullable = false, length = 64)
    private String secretKeyIdentifier;

    @Column(name = "encrypted_secret_payload", nullable = false, columnDefinition = "TEXT")
    private String encryptedSecretPayload; // Stored as AES-256-GCM envelope v1:...

    @Column(name = "signature_algorithm", nullable = false, length = 32)
    @Builder.Default
    private String signatureAlgorithm = "HmacSHA256";

    @Column(name = "signature_header", nullable = false, length = 64)
    @Builder.Default
    private String signatureHeader = "X-Hyrr-Signature-256";

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, PAUSED, REVOKED

    @Column(name = "consecutive_failures", nullable = false)
    @Builder.Default
    private Integer consecutiveFailures = 0;

    @Column(name = "last_delivery_at")
    private OffsetDateTime lastDeliveryAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}

