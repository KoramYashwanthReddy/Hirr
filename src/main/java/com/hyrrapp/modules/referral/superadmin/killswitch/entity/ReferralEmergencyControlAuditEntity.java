package com.hyrrapp.modules.referral.superadmin.killswitch.entity;

import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlAction;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Append-only immutable audit log recording all emergency control transitions.
 */
@Entity
@Table(
        name = "referral_emergency_control_audits",
        indexes = {
                @Index(name = "idx_reca_control_id", columnList = "control_id"),
                @Index(name = "idx_reca_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReferralEmergencyControlAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "control_id", nullable = false)
    private Long controlId;

    @Enumerated(EnumType.STRING)
    @Column(name = "control_type", nullable = false, length = 64)
    private ReferralEmergencyControlType controlType;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, length = 32)
    private EmergencyControlScope scope;

    @Column(name = "target_campaign_id")
    private Long targetCampaignId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false, length = 32)
    private EmergencyControlAction action;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "incident_reference", length = 100)
    private String incidentReference;

    @Column(name = "operator_user_id")
    private Long operatorUserId;

    @Column(name = "operator_email", length = 255)
    private String operatorEmail;

    @Column(name = "previous_state_active")
    private Boolean previousStateActive;

    @Column(name = "new_state_active", nullable = false)
    private Boolean newStateActive;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

