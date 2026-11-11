package com.hyrrapp.modules.anomaly.entity;

import com.hyrrapp.modules.anomaly.model.ContextClassification;
import com.hyrrapp.modules.anomaly.model.DeviceCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_context_observations",
        indexes = {
                @Index(name = "idx_ref_ctx_obs_ref", columnList = "observation_reference", unique = true),
                @Index(name = "idx_ref_ctx_obs_subject", columnList = "subject_id"),
                @Index(name = "idx_ref_ctx_obs_company", columnList = "company_id"),
                @Index(name = "idx_ref_ctx_obs_net_hmac", columnList = "network_hmac"),
                @Index(name = "idx_ref_ctx_obs_cli_hmac", columnList = "client_id_hmac"),
                @Index(name = "idx_ref_ctx_obs_observed", columnList = "observed_at"),
                @Index(name = "idx_ref_ctx_obs_retention", columnList = "retention_until")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralContextObservationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "observation_reference", nullable = false, unique = true, length = 64)
    private String observationReference;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "subject_type", nullable = false, length = 50)
    @Builder.Default
    private String subjectType = "ACCOUNT";

    @Column(name = "subject_id", nullable = false, length = 100)
    private String subjectId;

    @Column(name = "session_id", length = 100)
    private String sessionId;

    @Column(name = "client_id_hmac", length = 128)
    private String clientIdHmac;

    @Column(name = "browser_family", length = 50)
    private String browserFamily;

    @Column(name = "os_family", length = 50)
    private String osFamily;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_category", nullable = false, length = 50)
    @Builder.Default
    private DeviceCategory deviceCategory = DeviceCategory.UNKNOWN;

    @Column(name = "network_prefix", length = 100)
    private String networkPrefix;

    @Column(name = "network_hmac", nullable = false, length = 128)
    private String networkHmac;

    @Column(name = "hmac_key_version", nullable = false, length = 16)
    @Builder.Default
    private String hmacKeyVersion = "v1";

    @Enumerated(EnumType.STRING)
    @Column(name = "context_classification", nullable = false, length = 50)
    @Builder.Default
    private ContextClassification contextClassification = ContextClassification.NEW_CONTEXT;

    @Column(name = "activity_type", nullable = false, length = 64)
    private String activityType;

    @Column(name = "observed_at", nullable = false, updatable = false)
    private LocalDateTime observedAt;

    @Column(name = "retention_until", nullable = false)
    private LocalDateTime retentionUntil;

    @PrePersist
    public void prePersist() {
        if (observedAt == null) {
            observedAt = LocalDateTime.now();
        }
        if (retentionUntil == null) {
            retentionUntil = observedAt.plusDays(30); // 30-day bounded retention
        }
        if (subjectType == null) {
            subjectType = "ACCOUNT";
        }
        if (deviceCategory == null) {
            deviceCategory = DeviceCategory.UNKNOWN;
        }
        if (contextClassification == null) {
            contextClassification = ContextClassification.NEW_CONTEXT;
        }
        if (hmacKeyVersion == null) {
            hmacKeyVersion = "v1";
        }
    }
}

