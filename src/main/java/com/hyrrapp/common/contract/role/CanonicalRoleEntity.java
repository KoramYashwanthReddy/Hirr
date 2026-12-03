package com.hyrrapp.common.contract.role;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "iam_canonical_roles")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CanonicalRoleEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "canonical_id", nullable = false, length = 160, updatable = false) private String canonicalId;
    @Column(nullable = false, length = 60, updatable = false) private String namespace;
    @Column(name = "role_code", nullable = false, length = 80, updatable = false) private String roleCode;
    @Column(name = "tenant_id", updatable = false) private Long tenantId;
    @Column(name = "scope_type", nullable = false, length = 16, updatable = false) private String scopeType;
    @Column(nullable = false, length = 80) private String classification;
    @Column(nullable = false, length = 160) private String owner;
    @Column(nullable = false, length = 500) private String provenance;
    @Column(nullable = false, length = 1000) private String description;
    @Column(name = "protected_role", nullable = false) private boolean protectedRole;
    @Column(nullable = false, length = 20) private String lifecycle;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
}
