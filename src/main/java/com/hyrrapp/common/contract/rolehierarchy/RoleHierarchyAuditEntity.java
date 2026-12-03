package com.hyrrapp.common.contract.rolehierarchy;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "role_hierarchy_audit_events", indexes = {
        @Index(name = "idx_role_hierarchy_audit_definition_created", columnList = "definition_id,created_at")
})
@Getter @Builder @NoArgsConstructor @AllArgsConstructor
public class RoleHierarchyAuditEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "definition_id", nullable = false) private Long definitionId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(nullable = false, length = 40) private String action;
    @Column(nullable = false, length = 160) private String actor;
    @Column(nullable = false, length = 1000) private String details;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
}
