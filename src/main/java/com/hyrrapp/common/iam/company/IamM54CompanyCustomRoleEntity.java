package com.hyrrapp.common.iam.company;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_m54_company_custom_roles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamM54CompanyCustomRoleEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "role_code", nullable = false, length = 80)
    private String roleCode;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "classification", nullable = false, length = 64)
    private String classification;

    @Column(name = "description", nullable = false, length = 1000)
    private String description;

    @Column(name = "permission_keys_json", nullable = false, columnDefinition = "TEXT")
    private String permissionKeysJson;

    @Column(name = "source_role_code", length = 80)
    private String sourceRoleCode;

    @Column(name = "status", nullable = false, length = 24)
    private String status;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
        if (permissionKeysJson == null) permissionKeysJson = "[]";
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
