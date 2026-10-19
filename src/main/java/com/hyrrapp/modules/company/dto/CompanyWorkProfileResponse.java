package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyWorkProfileResponse {
    private Long membershipId;
    private Long userId;
    private Long companyId;
    private String companyName;
    private String companyLogoUrl;
    private CompanyRole role;
    private CompanyMemberStatus status;

    // Personal Identity (Read-only from User/UserProfile)
    private String personalName;
    private String personalEmail;
    private String personalAvatarUrl;

    // Company-specific Work Identity
    private String title;
    private String department;
    private Long departmentId;
    private String workEmail;
    private String workPhone;
    private String location;
    private String timeZone;
    private String about;
    private String employmentType;

    // Reporting Relationship
    private Long reportsToMemberId;
    private String reportsToMemberName;
    private String reportsToMemberTitle;

    // Access & Permissions
    private String accessType;
    private List<String> permissions;

    // Work Social Links & Skills
    private String linkedinUrl;
    private String twitterUrl;
    private String githubUrl;
    private String websiteUrl;
    private String experience;
    private List<String> skills;

    // Emergency Contact (Visible only to self or Admin/Owner)
    private String emergencyContactName;
    private String emergencyContactPhone;
    private String emergencyContactRelation;

    // Timestamps
    private LocalDateTime joinedAt;
    private String joinedAtFormatted;
    private LocalDateTime lastActive;
    private String lastActiveFormatted;
    private LocalDateTime updatedAt;
}
