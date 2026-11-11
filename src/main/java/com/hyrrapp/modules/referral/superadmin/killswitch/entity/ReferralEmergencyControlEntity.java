package com.hyrrapp.modules.referral.superadmin.killswitch.entity;

import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Authoritative entity for persistent referral emergency controls and kill switches (Module 85).
 */
@Entity
@Table(
        name = "referral_emergency_controls",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_rec_type_scope_campaign",
                        columnNames = {"control_type", "scope", "target_campaign_id"}
                )
        },
        indexes = {
                @Index(name = "idx_rec_active", columnList = "active"),
                @Index(name = "idx_rec_type_active", columnList = "control_type, active"),
                @Index(name = "idx_rec_campaign_active", columnList = "target_campaign_id, active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralEmergencyControlEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "control_type", nullable = false, length = 64)
    private ReferralEmergencyControlType controlType;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 32)
    @Builder.Default
    private EmergencyControlScope scope = EmergencyControlScope.GLOBAL;

    @Column(name = "target_campaign_id")
    private Long targetCampaignId;

    @Column(name = "target_campaign_title", length = 255)
    private String targetCampaignTitle;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = false;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "incident_reference", length = 100)
    private String incidentReference;

    @Column(name = "activated_by_user_id")
    private Long activatedByUserId;

    @Column(name = "activated_by_email", length = 255)
    private String activatedByEmail;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "deactivated_by_user_id")
    private Long deactivatedByUserId;

    @Column(name = "deactivated_by_email", length = 255)
    private String deactivatedByEmail;

    @Column(name = "deactivated_at")
    private LocalDateTime deactivatedAt;

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

