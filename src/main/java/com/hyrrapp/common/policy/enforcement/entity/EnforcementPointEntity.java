package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "iam_enforcement_points")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EnforcementPointEntity {
    @Id
    @Column(name = "id", length = 100)
    private String id;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "adapter_id", length = 64)
    private String adapterId;

    @Column(name = "layer", nullable = false, length = 40)
    private String layer;

    @Column(name = "location", nullable = false, length = 255)
    private String location;

    @Column(name = "resource_type", nullable = false, length = 80)
    private String resourceType;

    @Column(name = "action_name", nullable = false, length = 80)
    private String actionName;

    @Column(name = "canonical_permission", nullable = false, length = 160)
    private String canonicalPermission;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "required_obligations_json", nullable = false)
    private String requiredObligationsJson;

    @Column(name = "obligation_compatible", nullable = false)
    @Builder.Default
    private boolean obligationCompatible = false;

    @Column(name = "enforced_verified", nullable = false)
    @Builder.Default
    private boolean enforcedVerified = false;

    @Column(name = "missing_enforcement", nullable = false)
    @Builder.Default
    private boolean missingEnforcement = false;

    @Column(name = "verification_evidence", length = 500)
    private String verificationEvidence;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();
}
