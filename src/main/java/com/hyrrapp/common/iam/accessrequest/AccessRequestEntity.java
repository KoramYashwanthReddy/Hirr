package com.hyrrapp.common.iam.accessrequest;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import static com.hyrrapp.common.iam.accessrequest.AccessRequestModels.*;

@Entity
@Table(name = "iam_access_requests", indexes = {
        @Index(name = "idx_iam_access_request_requester_created", columnList = "requester_id,created_at"),
        @Index(name = "idx_iam_access_request_tenant_status_created", columnList = "tenant_id,status,created_at")})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class AccessRequestEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(name = "requester_id", nullable = false) private Long requesterId;
    @Column(name = "beneficiary_id", nullable = false) private Long beneficiaryId;
    @Enumerated(EnumType.STRING) @Column(name = "scope_type", nullable = false, length = 20) private ScopeType scopeType;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private RequestStatus status;
    @Column(nullable = false, length = 4000) private String justification;
    @Column(name = "request_digest", nullable = false, length = 64) private String requestDigest;
    @Column(name = "submitted_at") private Instant submittedAt;
    @Column(name = "decided_at") private Instant decidedAt;
    @Column(name = "valid_from") private Instant validFrom;
    @Column(name = "valid_until") private Instant validUntil;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;
    @PrePersist void create() { Instant now = Instant.now(); if (createdAt == null) createdAt = now; updatedAt = now; }
    @PreUpdate void update() { updatedAt = Instant.now(); }
}
