package com.hyrrapp.common.iam.matrix;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_m52_role_permission_mappings")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM52RolePermissionMappingEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "canonical_role_id", nullable = false, length = 160)
    private String canonicalRoleId;

    @Column(name = "permission_key", nullable = false, length = 180)
    private String permissionKey;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "scope_type", nullable = false, length = 16)
    private String scopeType;

    @Column(name = "mapping_effect", nullable = false, length = 20)
    private String mappingEffect;

    @Column(name = "conditional_expression", length = 300)
    private String conditionalExpression;

    @Column(name = "lifecycle_status", nullable = false, length = 24)
    private String lifecycleStatus;

    @Column(name = "governance_state", nullable = false, length = 24)
    private String governanceState;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;
}
