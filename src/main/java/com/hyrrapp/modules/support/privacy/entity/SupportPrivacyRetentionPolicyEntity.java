package com.hyrrapp.modules.support.privacy.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "support_privacy_retention_policies", indexes = {
    @Index(name = "idx_sprp_policy_id", columnList = "policyId"),
    @Index(name = "idx_sprp_resource_category", columnList = "resourceCategory"),
    @Index(name = "idx_sprp_company_scope", columnList = "companyScope"),
    @Index(name = "idx_sprp_is_active", columnList = "isActive")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SupportPrivacyRetentionPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "policy_name", nullable = false, length = 128)
    private String policyName;

    @Column(name = "resource_category", nullable = false, length = 64)
    private String resourceCategory; // SUPPORT_TICKETS, ATTACHMENTS, EXECUTIVE_EXPORTS, CUSTOMER_FEEDBACK, NOTIFICATIONS

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "retention_duration_days", nullable = false)
    private Integer retentionDurationDays;

    @Column(name = "retention_anchor", nullable = false, length = 64)
    private String retentionAnchor; // RECORD_CREATION, LAST_ACTIVITY, CASE_CLOSURE, ACCOUNT_CLOSURE

    @Column(name = "post_retention_action", nullable = false, length = 64)
    private String postRetentionAction; // SECURE_DELETE, ANONYMIZE, FIELD_REDACT, RESTRICT_ACCESS

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}

