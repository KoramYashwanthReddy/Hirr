package com.hyrrapp.identity.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Authoritative Identity User entity owned exclusively by Identity Service.
 * Isolates credentials, authentication state, and role claims from profile and domain details.
 */
@Entity
@Table(
        name = "users",
        indexes = {
                @Index(name = "idx_identity_users_email", columnList = "email", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IdentityUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", length = 100)
    private String name;

    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(name = "email", nullable = false, unique = true, length = 100)
    private String email;

    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "credential_version", nullable = false)
    @Builder.Default
    private long credentialVersion = 0;

    @Column(name = "failed_auth_count", nullable = false)
    @Builder.Default
    private int failedAuthCount = 0;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "last_authenticated_at")
    private LocalDateTime lastAuthenticatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 20)
    @Builder.Default
    private Role role = Role.USER;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "status", length = 30)
    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "two_factor_enabled")
    @Builder.Default
    private Boolean twoFactorEnabled = false;

    @Column(name = "account_expiry_date")
    private LocalDate accountExpiryDate;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isEnabled() {
        if (!active) {
            return false;
        }
        if (accountExpiryDate != null && accountExpiryDate.isBefore(LocalDate.now())) {
            return false;
        }
        return status == null || status.isBlank()
                || "ACTIVE".equalsIgnoreCase(status)
                || "APPROVED".equalsIgnoreCase(status);
    }

    public boolean isTwoFactorEnabled() {
        return twoFactorEnabled != null && twoFactorEnabled;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.twoFactorEnabled == null) {
            this.twoFactorEnabled = Boolean.FALSE;
        }
        if (this.email != null) {
            this.email = this.email.trim().toLowerCase(java.util.Locale.ROOT);
        }
        if (this.role == null) {
            this.role = Role.USER;
        }
        if (this.name == null || this.name.isBlank()) {
            String first = firstName != null ? firstName.trim() : "";
            String last = lastName != null ? lastName.trim() : "";
            this.name = (first + " " + last).trim();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
