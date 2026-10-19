package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TeamMemberResponse {
    private Long id;
    private Long userId;
    private String name;
    private String email;
    private String avatarUrl;
    private Long companyId;
    private String companyName;
    private String companyLogoUrl;
    private String companyStatus;
    private Boolean isCurrentContext;
    private Boolean isEligibleForWorkspace;
    private CompanyRole role;
    private CompanyMemberStatus status;
    private String department;
    private Long departmentId;
    private String title;
    private String workEmail;
    private String employmentType;
    private Long reportsToMemberId;
    private String reportsToMemberName;
    private String phone;
    private String location;
    private String timeZone;
    private String about;
    private String accessType;
    private String accessDescription;
    private List<String> permissions;
    private LocalDateTime lastActive;
    private String lastActiveFormatted;
    private LocalDateTime joinedAt;
    private String joinedAtFormatted;
    private LocalDateTime removedAt;
    private String removedAtFormatted;
    private String removedByName;
    private LocalDateTime createdAt;
}
