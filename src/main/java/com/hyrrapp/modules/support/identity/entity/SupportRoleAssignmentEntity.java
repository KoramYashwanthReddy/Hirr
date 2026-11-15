package com.hyrrapp.modules.support.identity.entity;

import com.hyrrapp.modules.auth.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_role_assignments",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_user_support_role_scope", columnNames = {"user_id", "support_role", "scope_type", "scope_id"})
        },
        indexes = {
                @Index(name = "idx_sra_assignment_id", columnList = "assignment_id", unique = true),
                @Index(name = "idx_sra_user_id", columnList = "user_id"),
                @Index(name = "idx_sra_role_status", columnList = "support_role, status"),
                @Index(name = "idx_sra_scope", columnList = "scope_type, scope_id"),
                @Index(name = "idx_sra_status_expiry", columnList = "status, expires_at"),
                @Index(name = "idx_sra_user_status", columnList = "user_id, status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRoleAssignmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "assignment_id", nullable = false, unique = true, length = 64)
    private String assignmentId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "user_email", nullable = false, length = 128)
    private String userEmail;

    @Enumerated(EnumType.STRING)
    @Column(name = "support_role", nullable = false, length = 64)
    private SupportRole supportRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    @Builder.Default
    private SupportScopeType scopeType = SupportScopeType.GLOBAL;

    @Column(name = "scope_id", length = 128)
    private String scopeId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private SupportAssignmentStatus status = SupportAssignmentStatus.ACTIVE;

    @Column(name = "effective_from", nullable = false)
    @Builder.Default
    private LocalDateTime effectiveFrom = LocalDateTime.now();

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "assignment_reason", nullable = false, columnDefinition = "TEXT")
    private String assignmentReason;

    @Column(name = "assigned_by", nullable = false, length = 128)
    private String assignedBy;

    @Column(name = "suspended_by", length = 128)
    private String suspendedBy;

    @Column(name = "suspension_reason", columnDefinition = "TEXT")
    private String suspensionReason;

    @Column(name = "revoked_by", length = 128)
    private String revokedBy;

    @Column(name = "revocation_reason", columnDefinition = "TEXT")
    private String revocationReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (this.effectiveFrom == null) {
            this.effectiveFrom = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
        if (this.status == null) {
            this.status = SupportAssignmentStatus.ACTIVE;
        }
        if (this.scopeType == null) {
            this.scopeType = SupportScopeType.GLOBAL;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}

