package com.hyrrapp.common.tenant.isolation.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "tenant_cross_company_authorizations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantCrossCompanyAuthEntity {

    @Id
    @Column(name = "auth_id", length = 64)
    private String authId;

    @Column(name = "source_company_id", nullable = false)
    private Long sourceCompanyId;

    @Column(name = "target_company_id", nullable = false)
    private Long targetCompanyId;

    @Column(name = "granted_user_id", nullable = false)
    private Long grantedUserId;

    @Column(name = "granted_user_email", length = 128, nullable = false)
    private String grantedUserEmail;

    @Column(name = "operation_scope", length = 64, nullable = false)
    private String operationScope; // SPECIALIST_SUPPORT, BILLING_AUDIT, ESCALATION_REVIEW, PARTNER_INTEGRATION

    @Column(name = "purpose", columnDefinition = "TEXT", nullable = false)
    private String purpose;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "status", length = 32, nullable = false)
    private String status; // ACTIVE, EXPIRED, REVOKED

    @Column(name = "authorized_by", length = 64, nullable = false)
    private String authorizedBy;

    @Column(name = "authorized_at")
    private Instant authorizedAt;

    @Column(name = "revoked_by", length = 64)
    private String revokedBy;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @PrePersist
    public void onPrePersist() {
        if (authorizedAt == null) authorizedAt = Instant.now();
        if (status == null) status = "ACTIVE";
    }

    public boolean isExpired() {
        return expiresAt != null && Instant.now().isAfter(expiresAt);
    }

    public boolean isValid() {
        return "ACTIVE".equalsIgnoreCase(status) && !isExpired();
    }
}

