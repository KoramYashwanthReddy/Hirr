package com.hyrrapp.common.contract.rolehierarchy;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "role_hierarchy_relationships", uniqueConstraints = @UniqueConstraint(
        name = "uk_role_hierarchy_relationship", columnNames = {"definition_id", "inheriting_role", "inherited_role", "relationship_type"}))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class RoleHierarchyRelationshipEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "definition_id", nullable = false)
    private RoleHierarchyDefinitionEntity definition;

    @Column(name = "inheriting_role", nullable = false, length = 120)
    private String inheritingRole;

    @Column(name = "inherited_role", nullable = false, length = 120)
    private String inheritedRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_type", nullable = false, length = 32)
    private RoleHierarchyModels.RelationshipType relationshipType;

    @Column(length = 120)
    private String scope;

    @Column(nullable = false, length = 160)
    @Builder.Default
    private String provenance = "MODULE_21_API";

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
