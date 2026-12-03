package com.hyrrapp.common.contract.rolehierarchy;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "role_hierarchy_definitions", indexes = {
        @Index(name = "idx_role_hierarchy_definitions_tenant_status", columnList = "tenant_id,status")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class RoleHierarchyDefinitionEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false)
    private long version;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RoleHierarchyModels.DefinitionStatus status;

    @Column(name = "created_by", nullable = false, length = 160)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "published_at")
    private Instant publishedAt;

    @OneToMany(mappedBy = "definition", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("inheritingRole ASC, inheritedRole ASC, id ASC")
    @Builder.Default
    private List<RoleHierarchyRelationshipEntity> relationships = new ArrayList<>();

    public void addRelationship(RoleHierarchyRelationshipEntity relationship) {
        relationships.add(relationship);
        relationship.setDefinition(this);
    }
}
