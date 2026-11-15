package com.hyrrapp.common.audit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_audit_legal_holds")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLegalHoldEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hold_id", nullable = false, unique = true, length = 64)
    private String holdId;

    @Column(name = "hold_name", nullable = false, length = 150)
    private String holdName;

    @Column(name = "target_scope_type", nullable = false, length = 64)
    private String targetScopeType; // AUDIT_EVENT, EVIDENCE, TENANT_ALL, USER_ALL, CATEGORY

    @Column(name = "target_scope_id", nullable = false, length = 255)
    private String targetScopeId;

    @Column(name = "company_id")
    private Long companyId;

    @Column(name = "company_scope", nullable = false, length = 128)
    private String companyScope;

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "initiator_email", nullable = false, length = 255)
    private String initiatorEmail;

    @Column(name = "status", nullable = false, length = 32)
    private String status; // ACTIVE, RELEASED

    @Column(name = "released_at")
    private Instant releasedAt;

    @Column(name = "released_by", length = 255)
    private String releasedBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (updatedAt == null) {
            updatedAt = Instant.now();
        }
        if (status == null) {
            status = "ACTIVE";
        }
        if (companyScope == null) {
            companyScope = "GLOBAL";
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = Instant.now();
    }
}

