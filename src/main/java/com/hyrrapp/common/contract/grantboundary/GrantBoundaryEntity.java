package com.hyrrapp.common.contract.grantboundary;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

/** Persisted scope evidence. A row alone never authorizes a grant. */
@Entity
@Table(name = "iam_grant_boundaries")
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class GrantBoundaryEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "actor_id", nullable = false) private Long actorId;
    @Column(name = "target_id", nullable = false) private Long targetId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "scope_type", nullable = false, length = 20) private String scopeType;
    @Column(nullable = false, length = 40) private String operation;
    @Column(name = "canonical_identifier", nullable = false, length = 180) private String canonicalIdentifier;
    @Column(nullable = false, length = 20) private String status;
    @Column(name = "valid_from", nullable = false) private Instant validFrom;
    @Column(name = "valid_until", nullable = false) private Instant validUntil;
    @Column(name = "approval_reference", nullable = false, length = 160) private String approvalReference;
    @Version @Column(nullable = false) private long version;
}
