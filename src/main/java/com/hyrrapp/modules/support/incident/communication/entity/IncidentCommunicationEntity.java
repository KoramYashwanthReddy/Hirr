package com.hyrrapp.modules.support.incident.communication.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "incident_communications", indexes = {
        @Index(name = "idx_icomm_ref", columnList = "communication_reference", unique = true),
        @Index(name = "idx_icomm_incident_id", columnList = "incident_id"),
        @Index(name = "idx_icomm_type", columnList = "communication_type"),
        @Index(name = "idx_icomm_status", columnList = "lifecycle_status"),
        @Index(name = "idx_icomm_visibility", columnList = "visibility"),
        @Index(name = "idx_icomm_audience", columnList = "intended_audience"),
        @Index(name = "idx_icomm_author", columnList = "author_user_id"),
        @Index(name = "idx_icomm_published_at", columnList = "published_at"),
        @Index(name = "idx_icomm_created_at", columnList = "created_at")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentCommunicationEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "communication_reference", nullable = false, unique = true, length = 64)
    private String communicationReference;

    @Column(name = "incident_id")
    private Long incidentId;

    @Column(name = "incident_reference", nullable = false, length = 64)
    private String incidentReference;

    @Column(name = "communication_type", nullable = false, length = 64)
    private String communicationType;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "message_body", nullable = false, columnDefinition = "TEXT")
    private String messageBody;

    @Column(name = "intended_audience", nullable = false, length = 64)
    @Builder.Default
    private String intendedAudience = "INTERNAL_STAFF";

    @Column(name = "visibility", nullable = false, length = 64)
    @Builder.Default
    private String visibility = "INTERNAL_ONLY";

    @Column(name = "lifecycle_status", nullable = false, length = 64)
    @Builder.Default
    private String lifecycleStatus = "DRAFT";

    @Column(name = "current_version", nullable = false)
    @Builder.Default
    private Integer currentVersion = 1;

    @Column(name = "author_user_id", nullable = false, length = 64)
    private String authorUserId;

    @Column(name = "author_name", nullable = false, length = 255)
    private String authorName;

    @Column(name = "author_email", length = 255)
    private String authorEmail;

    @Column(name = "author_role", length = 64)
    private String authorRole;

    @Column(name = "approver_user_id", length = 64)
    private String approverUserId;

    @Column(name = "approver_name", length = 255)
    private String approverName;

    @Column(name = "approver_email", length = 255)
    private String approverEmail;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Column(name = "approval_notes", columnDefinition = "TEXT")
    private String approvalNotes;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "publisher_user_id", length = 64)
    private String publisherUserId;

    @Column(name = "publisher_name", length = 255)
    private String publisherName;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "scheduled_publish_at")
    private LocalDateTime scheduledPublishAt;

    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    @Column(name = "withdrawn_by_user_id", length = 64)
    private String withdrawnByUserId;

    @Column(name = "withdrawn_by_name", length = 255)
    private String withdrawnByName;

    @Column(name = "withdrawal_reason", columnDefinition = "TEXT")
    private String withdrawalReason;

    @Column(name = "is_corrected", nullable = false)
    @Builder.Default
    private Boolean isCorrected = false;

    @Column(name = "corrected_by_communication_id")
    private Long correctedByCommunicationId;

    @Column(name = "corrected_communication_reference", length = 64)
    private String correctedCommunicationReference;

    @Column(name = "correction_summary", columnDefinition = "TEXT")
    private String correctionSummary;

    @Column(name = "estimated_next_update_at")
    private LocalDateTime estimatedNextUpdateAt;

    @Column(name = "service_status_impact", length = 64)
    private String serviceStatusImpact;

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

