package com.hyrrapp.common.workflow.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Entity
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "support_workflow_role_matrix")
public class SupportWorkflowRoleMatrixEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "role_name", nullable = false, unique = true, length = 64)
    private String roleName;

    @Column(name = "category", nullable = false, length = 64)
    private String category; // REQUESTER, FRONTLINE, TIER_2_TIER_3, SUPERVISOR, FINANCE_SUPPORT, COMPLIANCE_AUDIT, ADMINISTRATION, GLOBAL_EXECUTIVE

    @Column(name = "description", nullable = false, length = 255)
    private String description;

    @Column(name = "permitted_actions", nullable = false, columnDefinition = "TEXT")
    private String permittedActions;

    @Column(name = "restricted_actions", nullable = false, columnDefinition = "TEXT")
    private String restrictedActions;

    @Column(name = "tenant_scope", nullable = false, length = 64)
    private String tenantScope;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = OffsetDateTime.now();
        if (tenantScope == null) tenantScope = "TENANT_ISOLATED";
    }
}

