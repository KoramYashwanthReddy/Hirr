package com.hyrrapp.modules.support.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_billing_cases",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sbc_case_id", columnNames = {"case_id"}),
                @UniqueConstraint(name = "uk_sbc_case_reference", columnNames = {"case_reference"})
        },
        indexes = {
                @Index(name = "idx_sbc_case_id", columnList = "case_id"),
                @Index(name = "idx_sbc_case_ref", columnList = "case_reference"),
                @Index(name = "idx_sbc_ticket_ref", columnList = "ticket_reference"),
                @Index(name = "idx_sbc_category", columnList = "category"),
                @Index(name = "idx_sbc_user_id", columnList = "user_id"),
                @Index(name = "idx_sbc_company_id", columnList = "company_id"),
                @Index(name = "idx_sbc_sub_id", columnList = "subscription_id"),
                @Index(name = "idx_sbc_status", columnList = "status"),
                @Index(name = "idx_sbc_priority", columnList = "priority"),
                @Index(name = "idx_sbc_specialist", columnList = "assigned_specialist_id"),
                @Index(name = "idx_sbc_created_at", columnList = "created_at DESC")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportBillingCaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "case_id", nullable = false, unique = true, length = 64)
    private String caseId;

    @Column(name = "case_reference", nullable = false, unique = true, length = 64)
    private String caseReference;

    @Column(name = "ticket_reference", length = 64)
    private String ticketReference;

    @Column(name = "category", nullable = false, length = 64)
    private String category;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "summary", columnDefinition = "TEXT")
    private String summary;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_email", length = 255)
    private String userEmail;

    @Column(name = "user_name", length = 255)
    private String userName;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_name", length = 255)
    private String companyName;

    @Column(name = "subscription_id")
    private Long subscriptionId;

    @Column(name = "subscription_reference", length = 64)
    private String subscriptionReference;

    @Column(name = "invoice_id")
    private Long invoiceId;

    @Column(name = "invoice_number", length = 100)
    private String invoiceNumber;

    @Column(name = "transaction_id")
    private Long transactionId;

    @Column(name = "transaction_no", length = 100)
    private String transactionNo;

    @Column(name = "status", nullable = false, length = 40)
    @Builder.Default
    private String status = "OPEN";

    @Column(name = "priority", nullable = false, length = 30)
    @Builder.Default
    private String priority = "MEDIUM";

    @Column(name = "severity", nullable = false, length = 30)
    @Builder.Default
    private String severity = "MODERATE";

    @Column(name = "assigned_specialist_id", length = 64)
    private String assignedSpecialistId;

    @Column(name = "assigned_specialist_name", length = 255)
    private String assignedSpecialistName;

    @Column(name = "assigned_team_id", length = 64)
    private String assignedTeamId;

    @Column(name = "assigned_team_name", length = 255)
    private String assignedTeamName;

    @Column(name = "resolution_outcome", length = 64)
    private String resolutionOutcome;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resolved_by_id", length = 64)
    private String resolvedById;

    @Column(name = "resolved_by_name", length = 255)
    private String resolvedByName;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "escalation_reason", length = 255)
    private String escalationReason;

    @Column(name = "escalated_to_team", length = 64)
    private String escalatedToTeam;

    @Column(name = "escalated_at")
    private LocalDateTime escalatedAt;

    @Column(name = "last_activity_at", nullable = false)
    private LocalDateTime lastActivityAt;

    @Column(name = "sla_due_at")
    private LocalDateTime slaDueAt;

    @Column(name = "created_by_id", nullable = false, length = 64)
    private String createdById;

    @Column(name = "created_by_name", nullable = false, length = 255)
    private String createdByName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (this.lastActivityAt == null) {
            this.lastActivityAt = LocalDateTime.now();
        }
    }
}

