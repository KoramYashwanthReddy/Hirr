package com.hyrrapp.modules.support.attachment.entity;

import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@Table(name = "support_retention_policies")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRetentionPolicyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "policy_id", nullable = false, unique = true, length = 64)
    private String policyId;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "scope", nullable = false, length = 32)
    @Builder.Default
    private String scope = "GLOBAL"; // 'GLOBAL', 'COMPANY', 'CATEGORY'

    @Column(name = "company_id", nullable = false, length = 64)
    @Builder.Default
    private String companyId = "GLOBAL";

    @Column(name = "category", length = 64)
    private String category;

    @Column(name = "retention_days", nullable = false)
    @Builder.Default
    private Integer retentionDays = 365;

    @Column(name = "calculation_basis", nullable = false, length = 32)
    @Builder.Default
    private String calculationBasis = "CREATION_TIME"; // 'CREATION_TIME', 'RELEASE_TIME'

    @Column(name = "expiry_action", nullable = false, length = 32)
    @Builder.Default
    private String expiryAction = "SOFT_DELETE"; // 'SOFT_DELETE', 'PERMANENT_DELETE'

    @Column(name = "allow_hold_override", nullable = false)
    @Builder.Default
    private Boolean allowHoldOverride = true;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "ACTIVE"; // 'ACTIVE', 'INACTIVE'

    @Column(name = "version", nullable = false)
    @Builder.Default
    private Integer version = 1;

    @Column(name = "effective_from", nullable = false)
    @Builder.Default
    private Instant effectiveFrom = Instant.now();

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
