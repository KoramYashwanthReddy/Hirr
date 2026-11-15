package com.hyrrapp.common.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "app_privacy_retention_holds")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyRetentionHoldEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hold_id", length = 60, nullable = false, unique = true)
    private String holdId;

    @Column(name = "hold_name", length = 150, nullable = false)
    private String holdName;

    @Column(name = "hold_type", length = 60, nullable = false)
    private String holdType; // LEGAL_HOLD, REGULATORY_HOLD, SECURITY_INVESTIGATION, DISPUTE

    @Column(name = "target_subject_identifier", length = 150, nullable = false)
    private String targetSubjectIdentifier;

    @Column(name = "company_scope", length = 100, nullable = false)
    @Builder.Default
    private String companyScope = "GLOBAL";

    @Column(name = "reason", columnDefinition = "TEXT", nullable = false)
    private String reason;

    @Column(name = "initiator_email", length = 150, nullable = false)
    private String initiatorEmail;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "ACTIVE"; // ACTIVE, RELEASED

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "released_by", length = 100)
    private String releasedBy;

    @Column(name = "release_notes", columnDefinition = "TEXT")
    private String releaseNotes;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

