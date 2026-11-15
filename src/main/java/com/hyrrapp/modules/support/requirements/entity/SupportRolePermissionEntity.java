package com.hyrrapp.modules.support.requirements.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "support_role_permissions")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRolePermissionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "role_name", nullable = false, length = 64)
    private String roleName;

    @Column(name = "role_type", nullable = false, length = 32)
    private String roleType; // EXISTING_HIRRAPP_ROLE vs DEDICATED_SUPPORT_ROLE

    @Column(name = "capability", nullable = false, length = 128)
    private String capability;

    @Column(name = "domain", nullable = false, length = 64)
    private String domain;

    @Enumerated(EnumType.STRING)
    @Column(name = "permission_state", nullable = false, length = 32)
    private PermissionState permissionState;

    @Column(name = "resource_scope", nullable = false, length = 128)
    private String resourceScope;

    @Column(name = "ownership_conditions", columnDefinition = "TEXT")
    private String ownershipConditions;

    @Column(name = "additional_approvals", length = 255)
    private String additionalApprovals;

    @Column(name = "prohibited_actions", nullable = false, columnDefinition = "TEXT")
    private String prohibitedActions;

    @Column(name = "audit_requirements", nullable = false, columnDefinition = "TEXT")
    private String auditRequirements;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

