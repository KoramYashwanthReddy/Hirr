package com.hyrrapp.common.contract.accessassignment;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "iam_access_assignment_audit", indexes = @Index(name = "idx_iam_access_assignment_audit_target_created", columnList = "target_type,target_id,created_at"))
@Getter @Builder @NoArgsConstructor @AllArgsConstructor
public class AccessAssignmentAuditEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "target_type", nullable = false, length = 30) private String targetType;
    @Column(name = "target_id", nullable = false) private Long targetId;
    @Column(name = "principal_id", nullable = false) private Long principalId;
    @Column(name = "tenant_id") private Long tenantId;
    @Column(nullable = false, length = 40) private String action;
    @Column(nullable = false, length = 160) private String actor;
    @Column(nullable = false, length = 500) private String details;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
}
