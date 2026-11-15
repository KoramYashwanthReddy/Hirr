package com.hyrrapp.modules.support.security.operations.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "support_security_access_review_campaigns", indexes = {
    @Index(name = "idx_sec_arc_id", columnList = "campaign_id"),
    @Index(name = "idx_sec_arc_scope", columnList = "scope_type"),
    @Index(name = "idx_sec_arc_status", columnList = "status"),
    @Index(name = "idx_sec_arc_company", columnList = "company_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportAccessReviewCampaignEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_id", nullable = false, unique = true, length = 64)
    private String campaignId;

    @Column(name = "name", nullable = false, length = 256)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "scope_type", nullable = false, length = 64)
    private String scopeType; // GLOBAL_PRIVILEGED, COMPANY_SCOPED, SUPPORT_ADMIN, SERVICE_IDENTITY, SENSITIVE_PERMISSIONS

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED

    @Column(name = "campaign_owner", nullable = false, length = 128)
    private String campaignOwner;

    @Column(name = "start_date", nullable = false)
    private OffsetDateTime startDate;

    @Column(name = "due_date", nullable = false)
    private OffsetDateTime dueDate;

    @Column(name = "total_items", nullable = false)
    @Builder.Default
    private Integer totalItems = 0;

    @Column(name = "reviewed_items", nullable = false)
    @Builder.Default
    private Integer reviewedItems = 0;

    @Column(name = "approved_items", nullable = false)
    @Builder.Default
    private Integer approvedItems = 0;

    @Column(name = "revoked_items", nullable = false)
    @Builder.Default
    private Integer revokedItems = 0;

    @Column(name = "remediation_pending_items", nullable = false)
    @Builder.Default
    private Integer remediationPendingItems = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}

