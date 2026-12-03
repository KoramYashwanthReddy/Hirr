package com.hyrrapp.common.iam.delegation;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "iam_delegations", indexes = {
        @Index(name = "idx_iam_delegations_recipient_status", columnList = "recipient_id,status"),
        @Index(name = "idx_iam_delegations_parent", columnList = "parent_delegation_id")})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class DelegationEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "delegator_id", nullable = false) private Long delegatorId;
    @Column(name = "recipient_id", nullable = false) private Long recipientId;
    @Column(name = "parent_delegation_id") private Long parentDelegationId;
    @Column(name = "root_delegation_id") private Long rootDelegationId;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private DelegationModels.ScopeType scopeType;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private DelegationModels.Status status;
    @Column(nullable = false, length = 4000) private String justification;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "security_revision", nullable = false) private long securityRevision;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;
    @PrePersist void create() { Instant now = Instant.now(); createdAt = now; updatedAt = now; }
    @PreUpdate void update() { updatedAt = Instant.now(); }
}
