package com.hyrrapp.modules.support.incident.escalation.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_escalations",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sesc_ref", columnNames = {"escalation_reference"})
        },
        indexes = {
                @Index(name = "idx_sesc_ref", columnList = "escalation_reference"),
                @Index(name = "idx_sesc_case_id", columnList = "case_id"),
                @Index(name = "idx_sesc_incident_id", columnList = "incident_id"),
                @Index(name = "idx_sesc_status", columnList = "status"),
                @Index(name = "idx_sesc_priority", columnList = "priority"),
                @Index(name = "idx_sesc_owner", columnList = "current_owner_id"),
                @Index(name = "idx_sesc_manager", columnList = "assigned_manager_id"),
                @Index(name = "idx_sesc_ack_status", columnList = "acknowledgement_status"),
                @Index(name = "idx_sesc_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportEscalationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "escalation_reference", nullable = false, unique = true, length = 64)
    private String escalationReference;

    @Column(name = "case_id", nullable = false, length = 64)
    private String caseId;

    @Column(name = "case_reference", nullable = false, length = 64)
    private String caseReference;

    @Column(name = "case_title")
    private String caseTitle;

    @Column(name = "incident_id")
    private Long incidentId;

    @Column(name = "incident_reference", length = 64)
    private String incidentReference;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "category_details", columnDefinition = "TEXT")
    private String categoryDetails;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "priority", nullable = false, length = 32)
    @Builder.Default
    private String priority = "P2_HIGH";

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "SUBMITTED";

    @Column(name = "requesting_user_id", nullable = false, length = 64)
    private String requestingUserId;

    @Column(name = "requesting_user_name", nullable = false)
    private String requestingUserName;

    @Column(name = "requesting_user_email")
    private String requestingUserEmail;

    @Column(name = "current_owner_id", length = 64)
    private String currentOwnerId;

    @Column(name = "current_owner_name")
    private String currentOwnerName;

    @Column(name = "current_owner_email")
    private String currentOwnerEmail;

    @Column(name = "assigned_manager_id", length = 64)
    private String assignedManagerId;

    @Column(name = "assigned_manager_name")
    private String assignedManagerName;

    @Column(name = "acknowledgement_status", nullable = false, length = 32)
    @Builder.Default
    private String acknowledgementStatus = "UNASSIGNED";

    @Column(name = "acknowledged_at")
    private LocalDateTime acknowledgedAt;

    @Column(name = "target_acknowledgement_at")
    private LocalDateTime targetAcknowledgementAt;

    @Column(name = "target_response_at")
    private LocalDateTime targetResponseAt;

    @Column(name = "target_resolution_at")
    private LocalDateTime targetResolutionAt;

    @Column(name = "is_deadline_breached", nullable = false)
    @Builder.Default
    private Boolean isDeadlineBreached = false;

    @Column(name = "breached_deadline_type", length = 32)
    @Builder.Default
    private String breachedDeadlineType = "NONE";

    @Column(name = "sla_paused", nullable = false)
    @Builder.Default
    private Boolean slaPaused = false;

    @Column(name = "sla_pause_reason", columnDefinition = "TEXT")
    private String slaPauseReason;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by_id", length = 64)
    private String resolvedById;

    @Column(name = "resolved_by_name")
    private String resolvedByName;

    @Column(name = "closure_summary", columnDefinition = "TEXT")
    private String closureSummary;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "closed_by_id", length = 64)
    private String closedById;

    @Column(name = "closed_by_name")
    private String closedByName;

    @Column(name = "reopen_reason", columnDefinition = "TEXT")
    private String reopenReason;

    @Column(name = "reopened_at")
    private LocalDateTime reopenedAt;

    @Column(name = "reopened_by_id", length = 64)
    private String reopenedById;

    @Column(name = "reopened_by_name")
    private String reopenedByName;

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

