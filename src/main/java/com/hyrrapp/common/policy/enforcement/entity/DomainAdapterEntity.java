package com.hyrrapp.common.policy.enforcement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "iam_domain_adapters")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DomainAdapterEntity {
    @Id
    @Column(name = "id", length = 64)
    private String id;

    @Column(name = "domain_id", nullable = false, length = 80)
    private String domainId;

    @Column(name = "owning_module", nullable = false, length = 120)
    private String owningModule;

    @Column(name = "owning_service", nullable = false, length = 120)
    private String owningService;

    @Column(name = "adapter_version", nullable = false, length = 32)
    private String adapterVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "supported_resources_json", nullable = false)
    private String supportedResourcesJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "supported_actions_json", nullable = false)
    private String supportedActionsJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "supported_permissions_json", nullable = false)
    private String supportedPermissionsJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "required_context_json", nullable = false)
    private String requiredContextJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "supported_obligations_json", nullable = false)
    private String supportedObligationsJson;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "supported_modes_json", nullable = false)
    private String supportedModesJson;

    @Column(name = "compatibility_status", nullable = false, length = 32)
    private String compatibilityStatus;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "compatibility_findings_json", nullable = false)
    private String compatibilityFindingsJson;

    @Column(name = "lifecycle_state", nullable = false, length = 32)
    private String lifecycleState;

    @Column(name = "verification_status", nullable = false, length = 40)
    private String verificationStatus;

    @Column(name = "security_revision", nullable = false)
    @Builder.Default
    private Long securityRevision = 1L;

    @Column(name = "registered_by", nullable = false, length = 160)
    private String registeredBy;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    @Version
    @Column(name = "version", nullable = false)
    @Builder.Default
    private Long version = 0L;
}
