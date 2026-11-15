package com.hyrrapp.common.iam.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "iam_step_up_authorizations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StepUpAuthorizationEntity {

    @Id
    @Column(name = "auth_token", length = 64)
    private String authToken;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", length = 128, nullable = false)
    private String userEmail;

    @Column(name = "operation_scope", length = 64, nullable = false)
    private String operationScope;

    @Column(name = "verified_at", nullable = false)
    private Instant verifiedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed", nullable = false)
    @Builder.Default
    private Boolean consumed = false;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @PrePersist
    public void onPrePersist() {
        if (verifiedAt == null) verifiedAt = Instant.now();
        if (consumed == null) consumed = false;
    }

    public boolean isExpired() {
        return expiresAt != null && Instant.now().isAfter(expiresAt);
    }

    public boolean isValid() {
        return Boolean.FALSE.equals(consumed) && !isExpired();
    }
}

