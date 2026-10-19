package com.hyrrapp.modules.billing.security;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "billing_security_authorization_audits", indexes = {
        @Index(name = "idx_sec_auth_audit_actor", columnList = "actor_user_id, created_at DESC"),
        @Index(name = "idx_sec_auth_audit_outcome", columnList = "outcome, created_at DESC"),
        @Index(name = "idx_sec_auth_audit_res", columnList = "resource_type, resource_id"),
        @Index(name = "idx_sec_auth_audit_tenant", columnList = "tenant_id, created_at DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingSecurityAuthorizationAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "audit_id", nullable = false, unique = true, length = 128)
    private String auditId;

    @Column(name = "actor_user_id")
    private Long actorUserId;

    @Column(name = "actor_email", nullable = false, length = 150)
    private String actorEmail;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(name = "resource_type", nullable = false, length = 64)
    private String resourceType;

    @Column(name = "resource_id", length = 128)
    private String resourceId;

    @Column(name = "tenant_id", length = 100)
    private String tenantId;

    @Column(nullable = false, length = 40)
    private String outcome;

    @Column(nullable = false, length = 30)
    @Builder.Default
    private String severity = "HIGH";

    @Column(name = "denial_reason", length = 500)
    private String denialReason;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    public void onPrePersist() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
