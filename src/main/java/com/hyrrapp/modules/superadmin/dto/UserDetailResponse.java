package com.hyrrapp.modules.superadmin.dto;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Rich user detail response for the Super Admin "User Details" modal.
 * Combines user entity data with audit activity for the right-panel stats.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserDetailResponse {

    // ── Core identity ──────────────────────────────────────────────────────────
    private Long id;
    private String name;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;
    private boolean active;
    private String phone;
    private String department;
    private String title;
    private String workLocation;
    private String timezone;
    private String employeeId;
    private Boolean twoFactorEnabled;
    private Integer profileCompletionPercentage;

    // ── Timestamps ─────────────────────────────────────────────────────────────
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // ── Computed / enriched fields ─────────────────────────────────────────────
    /** Account type label shown in UI (e.g. "System Account", "Platform Administrator", "Registered User") */
    private String accountType;

    /** How the account was sourced (e.g. "System Initialization", "Admin Created", "Self Registration") */
    private String accountSource;

    /** Account age in days since createdAt */
    private long accountAgeDays;

    /**
     * Total audit log entries where this user is the target — used as a login-count proxy.
     * In a real system with session tracking you'd use a dedicated table; here we count
     * USER_LOGGED_IN audit events for this user.
     */
    private long loginCount;

    /** Counts for user subtabs */
    private long applicationsCount;
    private long interviewsCount;
    private long savedJobsCount;
    private long documentsCount;
    private long educationCount;
    private long experienceCount;

    /** Last login timestamp derived from most recent audit log entry for this user */
    private LocalDateTime lastLogin;

    /** Time zone — defaults to Asia/Kolkata for this platform */
    private String timeZone;

    // ── Recent Activity (top 5 audit log entries for this user) ───────────────
    private List<AuditLogResponse> recentActivity;

    // ── Factory ───────────────────────────────────────────────────────────────
    public static UserDetailResponse fromEntity(User user, List<AuditLogResponse> recentActivity, long loginCount) {
        return fromEntity(user, recentActivity, loginCount, 0, 0, 0, 0, 0, 0);
    }

    public static UserDetailResponse fromEntity(
            User user,
            List<AuditLogResponse> recentActivity,
            long loginCount,
            long applicationsCount,
            long interviewsCount,
            long savedJobsCount,
            long documentsCount,
            long educationCount,
            long experienceCount) {
        if (user == null) return null;

        String accountType = deriveAccountType(user.getRole());
        String accountSource = deriveAccountSource(user.getRole());

        long ageDays = 0;
        LocalDateTime lastLogin = null;
        if (user.getCreatedAt() != null) {
            ageDays = java.time.temporal.ChronoUnit.DAYS.between(user.getCreatedAt().toLocalDate(), java.time.LocalDate.now());
        }
        if (recentActivity != null && !recentActivity.isEmpty()) {
            lastLogin = recentActivity.get(0).getTimestamp();
        }
        if (lastLogin == null) {
            lastLogin = user.getUpdatedAt() != null ? user.getUpdatedAt() : user.getCreatedAt();
        }

        return UserDetailResponse.builder()
                .id(user.getId())
                .name(user.getName())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole())
                .active(user.isActive())
                .phone(user.getPhone())
                .department(user.getDepartment())
                .title(user.getTitle())
                .workLocation(user.getWorkLocation())
                .timezone(user.getTimezone())
                .employeeId(user.getEmployeeId())
                .twoFactorEnabled(user.getTwoFactorEnabled())
                .createdAt(user.getCreatedAt())
                .updatedAt(user.getUpdatedAt())
                .accountType(accountType)
                .accountSource(accountSource)
                .accountAgeDays(ageDays)
                .loginCount(loginCount)
                .applicationsCount(applicationsCount)
                .interviewsCount(interviewsCount)
                .savedJobsCount(savedJobsCount)
                .documentsCount(documentsCount)
                .educationCount(educationCount)
                .experienceCount(experienceCount)
                .lastLogin(lastLogin)
                .timeZone(user.getTimezone() != null ? user.getTimezone() : "Asia/Kolkata (IST)")
                .recentActivity(recentActivity)
                .build();
    }

    private static String deriveAccountType(Role role) {
        return switch (role) {
            case SUPER_ADMIN -> "System Account";
            case ADMIN -> "Platform Administrator";
            default -> "Registered User";
        };
    }

    private static String deriveAccountSource(Role role) {
        return switch (role) {
            case SUPER_ADMIN -> "System Initialization";
            case ADMIN -> "Admin Created";
            default -> "Self Registration";
        };
    }
}
