package com.hyrrapp.common.tenant.isolation.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "tenant_resource_ownership_rules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantResourceOwnershipEntity {

    @Id
    @Column(name = "rule_id", length = 64)
    private String ruleId;

    @Column(name = "resource_type", length = 64, nullable = false, unique = true)
    private String resourceType;

    @Column(name = "ownership_column", length = 64, nullable = false)
    private String ownershipColumn;

    @Column(name = "parent_resource_type", length = 64)
    private String parentResourceType;

    @Column(name = "strict_hierarchical_check", nullable = false)
    private Boolean strictHierarchicalCheck;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (strictHierarchicalCheck == null) strictHierarchicalCheck = true;
    }
}

