package com.hyrrapp.common.secrets.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_secret_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppSecretVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "secret_key", length = 120, nullable = false)
    private String secretKey;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "masked_preview", length = 100, nullable = false)
    private String maskedPreview;

    @Column(name = "state", length = 40, nullable = false)
    @Builder.Default
    private String state = "ACTIVE"; // ACTIVE, RETIRING, RETIRED, REVOKED

    @Column(name = "activated_at", nullable = false)
    private Instant activatedAt;

    @Column(name = "retirement_grace_expires_at")
    private Instant retirementGraceExpiresAt;

    @Column(name = "retired_at")
    private Instant retiredAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @PrePersist
    public void onPrePersist() {
        if (activatedAt == null) activatedAt = Instant.now();
    }
}

