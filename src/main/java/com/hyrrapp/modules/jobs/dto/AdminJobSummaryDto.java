package com.hyrrapp.modules.jobs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdminJobSummaryDto {
    private Long id;
    private Long companyId;
    private String companyName;
    private String companyDomain;
    private String title;
    private String department;
    private String location;
    private String employmentType;
    private String experienceLevel;
    private String status;
    private String approvalStatus;
    private Integer applicationsCount;
    private Integer viewsCount;
    private Integer openingsCount;
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long assignedHiringManagerId;
    private String assignedHiringManagerName;
    private LocalDateTime publishedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime closedAt;
    private String closeReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
    private long reportCount;
    private boolean hasUnresolvedReports;
}
