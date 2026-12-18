package com.hyrrapp.modules.auth.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(
        name = "users",
        indexes = {
                @Index(name = "idx_users_email", columnList = "email", unique = true)
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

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

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "profile_data", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> profileData = new HashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "preferences", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> preferences = new HashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "onboarding_state", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> onboardingState = new HashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "security_profile", nullable = false, columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> securityProfile = new HashMap<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 50)
    @Builder.Default
    private Role role = Role.USER;

    @Column(name = "active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "deleted", columnDefinition = "boolean default false")
    @Builder.Default
    private boolean deleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "phone", length = 30)
    private String phone;

    @Column(name = "bio", length = 1000)
    private String bio;

    @Column(name = "title", length = 100)
    private String title;

    @Column(name = "department", length = 100)
    private String department;

    @Column(name = "work_location", length = 100)
    private String workLocation;

    @Column(name = "timezone", length = 50)
    private String timezone;

    @Column(name = "employee_id", length = 50)
    private String employeeId;

    @Column(name = "two_factor_enabled")
    @Builder.Default
    private Boolean twoFactorEnabled = false;

    @Column(name = "status", length = 30)
    private String status;

    @Column(name = "company_name", length = 100)
    private String companyName;

    @Column(name = "assigned_manager", length = 100)
    private String assignedManager;

    @Column(name = "account_expiry_date")
    private java.time.LocalDate accountExpiryDate;

    @Column(name = "notes", length = 1000)
    private String notes;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<com.hyrrapp.modules.application.entity.JobApplication> applications = new java.util.ArrayList<>();

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<com.hyrrapp.modules.notification.entity.Notification> notifications = new java.util.ArrayList<>();

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private com.hyrrapp.modules.notification.entity.NotificationPreference notificationPreference;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private com.hyrrapp.modules.preference.entity.UserPreference userPreference;

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @Transient
    private com.hyrrapp.modules.user.entity.UserProfile userProfile;

    public com.hyrrapp.modules.user.entity.UserProfile getUserProfile() {
        if (userProfile == null && profileData != null && profileData.get("profile") instanceof Map<?, ?> profile) {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper()
                    .findAndRegisterModules()
                    .setPropertyNamingStrategy(com.fasterxml.jackson.databind.PropertyNamingStrategies.SNAKE_CASE)
                    .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
            userProfile = mapper.convertValue(profile, com.hyrrapp.modules.user.entity.UserProfile.class);
            userProfile.setUser(this);
            userProfile.setId(id);
        }
        return userProfile;
    }

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<com.hyrrapp.modules.email.entity.EmailMessage> emails = new java.util.ArrayList<>();

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<com.hyrrapp.modules.calendar.entity.CalendarConnection> calendarConnections = new java.util.ArrayList<>();

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent> externalCalendarEvents = new java.util.ArrayList<>();

    @lombok.ToString.Exclude
    @lombok.EqualsAndHashCode.Exclude
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private java.util.List<com.hyrrapp.modules.company.entity.CompanyMember> companyMembers = new java.util.ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public String getName() {
        if (name != null && !name.isBlank()) {
            return name;
        }
        if (firstName != null || lastName != null) {
            String first = firstName != null ? firstName.trim() : "";
            String last = lastName != null ? lastName.trim() : "";
            return (first + " " + last).trim();
        }
        return null;
    }

    public void setName(String name) {
        this.name = name;
        if (name != null && !name.isBlank()) {
            String trimmed = name.trim();
            String[] parts = trimmed.split("\\s+", 2);
            this.firstName = parts[0];
            this.lastName = parts.length > 1 ? parts[1] : "";
        }
    }

    public boolean isEnabled() {
        if (!active || deleted) {
            return false;
        }
        if (accountExpiryDate != null && accountExpiryDate.isBefore(java.time.LocalDate.now())) {
            return false;
        }
        return status == null || status.isBlank()
                || "ACTIVE".equalsIgnoreCase(status)
                || "APPROVED".equalsIgnoreCase(status);
    }

    public void setEnabled(boolean enabled) {
        this.active = enabled;
    }

    public Boolean getTwoFactorEnabled() {
        return twoFactorEnabled != null ? twoFactorEnabled : Boolean.FALSE;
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
        if (this.firstName == null || this.firstName.isBlank()) {
            if (this.name != null && !this.name.isBlank()) {
                String[] parts = this.name.trim().split("\\s+", 2);
                this.firstName = parts[0];
                this.lastName = parts.length > 1 ? parts[1] : "";
            } else {
                this.firstName = "";
                this.lastName = "";
            }
        }
        if (this.lastName == null) {
            this.lastName = "";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.twoFactorEnabled == null) {
            // A legacy/null value must fail closed. An unrelated user update
            // must never silently enable a second-factor requirement.
            this.twoFactorEnabled = Boolean.FALSE;
        }
        if (this.name == null || this.name.isBlank()) {
            String first = firstName != null ? firstName.trim() : "";
            String last = lastName != null ? lastName.trim() : "";
            this.name = (first + " " + last).trim();
        }
    }

    public static class UserBuilder {
        public UserBuilder enabled(boolean enabled) {
            return this.active(enabled);
        }
    }
}
