package com.hyrrapp.common.tenant.isolation.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "tenant_security_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TenantSecurityPolicyEntity {

    @Id
    @Column(name = "policy_id", length = 64)
    private String policyId;

    @Column(name = "policy_name", length = 128, nullable = false)
    private String policyName;

    @Column(name = "default_mode", length = 32, nullable = false)
    private String defaultMode; // FAIL_CLOSED, TIME_BOUNDED_GRANT

    @Column(name = "anti_idor_enabled", nullable = false)
    private Boolean antiIdorEnabled;

    @Column(name = "masking_status", length = 32, nullable = false)
    private String maskingStatus; // NOT_FOUND_404, FORBIDDEN_403

    @Column(name = "cross_company_allowed", nullable = false)
    private Boolean crossCompanyAllowed;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @PrePersist
    public void onPrePersist() {
        if (createdAt == null) createdAt = Instant.now();
        if (updatedAt == null) updatedAt = Instant.now();
        if (defaultMode == null) defaultMode = "FAIL_CLOSED";
        if (antiIdorEnabled == null) antiIdorEnabled = true;
        if (maskingStatus == null) maskingStatus = "NOT_FOUND_404";
        if (crossCompanyAllowed == null) crossCompanyAllowed = false;
    }

    @PreUpdate
    public void onPreUpdate() {
        updatedAt = Instant.now();
    }
}

