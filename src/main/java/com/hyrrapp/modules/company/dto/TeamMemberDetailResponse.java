package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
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
public class TeamMemberDetailResponse {
    private Long id;
    private Long userId;
    private String name;
    private String email;
    private String avatarUrl;
    private Long companyId;
    private String companyName;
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
    private LocalDateTime createdAt;

    private List<JobSummaryDto> assignedJobs;
    private List<InterviewSummaryDto> interviews;
    private List<ActivityLogDto> activityLogs;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class JobSummaryDto {
        private Long id;
        private String title;
        private String department;
        private String location;
        private String status;
        private Long applicantsCount;
        private String postedAtFormatted;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InterviewSummaryDto {
        private Long id;
        private String candidateName;
        private String jobTitle;
        private String scheduledAtFormatted;
        private String status;
        private String type;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivityLogDto {
        private Long id;
        private String action;
        private String description;
        private String timestampFormatted;
    }
}
