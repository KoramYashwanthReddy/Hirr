package com.hyrrapp.common.sso.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_sso_role_mappings",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_sso_role_config_group", columnNames = {"config_id", "external_group_name"})
        },
        indexes = {
                @Index(name = "idx_sso_role_config_id", columnList = "config_id")
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoRoleMappingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mapping_id", nullable = false, unique = true, length = 64)
    private String mappingId;

    @Column(name = "config_id", nullable = false, length = 64)
    private String configId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "external_group_name", nullable = false, length = 120)
    private String externalGroupName;

    @Column(name = "target_company_role", nullable = false, length = 32)
    private String targetCompanyRole; // COMPANY_ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER

    @Column(name = "is_privileged", nullable = false)
    @Builder.Default
    private Boolean isPrivileged = false;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "approved_by", length = 100)
    private String approvedBy;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

