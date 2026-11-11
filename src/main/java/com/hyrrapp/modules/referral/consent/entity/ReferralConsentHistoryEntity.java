package com.hyrrapp.modules.referral.consent.entity;

import com.hyrrapp.modules.referral.consent.model.CaptureMethod;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "referral_consent_history",
        indexes = {
                @Index(name = "idx_ref_consent_hist_consent", columnList = "consent_id"),
                @Index(name = "idx_ref_consent_hist_user", columnList = "candidate_user_id"),
                @Index(name = "idx_ref_consent_hist_created", columnList = "created_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralConsentHistoryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "consent_id", nullable = false)
    private Long consentId;

    @Column(name = "candidate_user_id", nullable = false)
    private Long candidateUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "consent_purpose", nullable = false, length = 64)
    private ConsentPurpose consentPurpose;

    @Column(name = "action", nullable = false, length = 32)
    private String action;

    @Column(name = "policy_version", nullable = false, length = 32)
    @Builder.Default
    private String policyVersion = "v1";

    @Enumerated(EnumType.STRING)
    @Column(name = "capture_method", nullable = false, length = 64)
    private CaptureMethod captureMethod;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

