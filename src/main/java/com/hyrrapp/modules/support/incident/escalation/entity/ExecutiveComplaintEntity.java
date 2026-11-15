package com.hyrrapp.modules.support.incident.escalation.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "executive_complaints",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_excomp_ref", columnNames = {"complaint_reference"})
        },
        indexes = {
                @Index(name = "idx_excomp_ref", columnList = "complaint_reference"),
                @Index(name = "idx_excomp_case_id", columnList = "case_id"),
                @Index(name = "idx_excomp_escalation_id", columnList = "escalation_id"),
                @Index(name = "idx_excomp_status", columnList = "status"),
                @Index(name = "idx_excomp_confidentiality", columnList = "confidentiality_level"),
                @Index(name = "idx_excomp_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutiveComplaintEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "complaint_reference", nullable = false, unique = true, length = 64)
    private String complaintReference;

    @Column(name = "case_id", length = 64)
    private String caseId;

    @Column(name = "case_reference", length = 64)
    private String caseReference;

    @Column(name = "escalation_id")
    private Long escalationId;

    @Column(name = "escalation_reference", length = 64)
    private String escalationReference;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "customer_contact_name")
    private String customerContactName;

    @Column(name = "customer_contact_email")
    private String customerContactEmail;

    @Column(name = "customer_contact_title", length = 128)
    private String customerContactTitle;

    @Column(name = "category", nullable = false, length = 64)
    @Builder.Default
    private String category = "SERVICE_QUALITY";

    @Column(name = "category_details", columnDefinition = "TEXT")
    private String categoryDetails;

    @Column(name = "intake_source", nullable = false, length = 64)
    @Builder.Default
    private String intakeSource = "EXECUTIVE_OUTREACH";

    @Column(name = "date_received", nullable = false)
    @Builder.Default
    private LocalDateTime dateReceived = LocalDateTime.now();

    @Column(name = "subject", nullable = false)
    private String subject;

    @Column(name = "summary", nullable = false, columnDefinition = "TEXT")
    private String summary;

    @Column(name = "detailed_description", nullable = false, columnDefinition = "TEXT")
    private String detailedDescription;

    @Column(name = "requested_outcome", columnDefinition = "TEXT")
    private String requestedOutcome;

    @Column(name = "confidentiality_level", nullable = false, length = 32)
    @Builder.Default
    private String confidentialityLevel = "RESTRICTED";

    @Column(name = "status", nullable = false, length = 64)
    @Builder.Default
    private String status = "RECEIVED";

    @Column(name = "assigned_manager_id", length = 64)
    private String assignedManagerId;

    @Column(name = "assigned_manager_name")
    private String assignedManagerName;

    @Column(name = "assigned_manager_email")
    private String assignedManagerEmail;

    @Column(name = "outcome_type", length = 64)
    private String outcomeType;

    @Column(name = "outcome_summary", columnDefinition = "TEXT")
    private String outcomeSummary;

    @Column(name = "resolution_summary", columnDefinition = "TEXT")
    private String resolutionSummary;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolved_by_id", length = 64)
    private String resolvedById;

    @Column(name = "resolved_by_name")
    private String resolvedByName;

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

