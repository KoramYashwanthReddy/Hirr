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
    private String userCode;
    private String name;
    private String firstName;
    private String lastName;
    private String email;
    private Role role;
    private boolean active;
    private String phone;
    private String department;
    private String title;
    private String company;
    private String companyName;
    private String workLocation;
    private String timezone;
    private String employeeId;
    private Boolean twoFactorEnabled;
    private Integer profileCompletionPercentage;

    // ── Extended Profile, Location & Administrative fields ───────────────────
    private String bio;
    private String headline;
    private String city;
    private String state;
    private String country;
    private String address;
    private String assignedManager;
    private java.time.LocalDate accountExpiryDate;
    private String notes;
    private String status;
    private String profilePhotoUrl;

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
        String formattedCode = String.format("USR%03d", user.getId());
        String compName = user.getCompanyName();
        if ((compName == null || compName.isBlank()) && user.getCompanyMembers() != null && !user.getCompanyMembers().isEmpty()) {
            compName = user.getCompanyMembers().get(0).getCompany() != null ? user.getCompanyMembers().get(0).getCompany().getName() : null;
        }

        String bio = user.getBio();
        String headline = null;
        String city = null;
        String state = null;
        String country = null;
        String address = null;
        String profilePhotoUrl = null;

        if (user.getUserProfile() != null) {
            com.hyrrapp.modules.user.entity.UserProfile prof = user.getUserProfile();
            if (bio == null || bio.isBlank()) {
                bio = prof.getAboutSummary();
            }
            headline = prof.getHeadline();
            city = prof.getCity();
            state = prof.getState();
            country = prof.getCountry();
            address = prof.getAddress();
            profilePhotoUrl = prof.getProfilePhotoUrl();
        }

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
                .userCode(formattedCode)
                .name(user.getName())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole())
                .active(user.isActive())
                .phone(user.getPhone())
                .department(user.getDepartment())
                .title(user.getTitle())
                .company(compName)
                .companyName(compName)
                .workLocation(user.getWorkLocation())
                .timezone(user.getTimezone())
                .employeeId(user.getEmployeeId())
                .twoFactorEnabled(user.getTwoFactorEnabled())
                .bio(bio)
                .headline(headline)
                .city(city)
                .state(state)
                .country(country)
                .address(address)
                .assignedManager(user.getAssignedManager())
                .accountExpiryDate(user.getAccountExpiryDate())
                .notes(user.getNotes())
                .status(user.getStatus() != null ? user.getStatus() : (user.isActive() ? "ACTIVE" : "SUSPENDED"))
                .profilePhotoUrl(profilePhotoUrl)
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
        if (role == null) return "Registered User";
        return switch (role) {
            case SUPER_ADMIN -> "System Account (Super Admin)";
            case SYSTEM_ADMIN -> "Platform Operations (System Admin)";
            case COMPANY_OWNER -> "Enterprise Workspace Owner";
            case COMPANY_ADMIN -> "Enterprise Administrator";
            case RECRUITER -> "Talent Acquisition Recruiter";
            case HIRING_MANAGER -> "Department Hiring Manager";
            case ADMIN -> "Platform Administrator";
            case USER -> "Candidate / Job Seeker";
            default -> "Registered User";
        };
    }

    private static String deriveAccountSource(Role role) {
        if (role == null) return "Self Registration";
        return switch (role) {
            case SUPER_ADMIN -> "System Initialization";
            case SYSTEM_ADMIN -> "Internal Infrastructure";
            case ADMIN -> "Admin Created";
            default -> "Self Registration";
        };
    }
}
