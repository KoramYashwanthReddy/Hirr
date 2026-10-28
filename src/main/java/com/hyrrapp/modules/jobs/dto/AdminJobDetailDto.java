package com.hyrrapp.modules.jobs.dto;

import com.hyrrapp.modules.superadmin.dto.ModerationReportResponse;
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
public class AdminJobDetailDto {
    private Long id;
    private Long version;
    private Long companyId;
    private String companyName;
    private String companyDomain;
    private Long userId;
    private String postedBy;
    private String title;
    private String subtitle;
    private String department;
    private String location;
    private String employmentType;
    private String experienceLevel;
    private String description;
    private String responsibilities;
    private String skills;
    private String salaryRange;
    private String applicationDeadline;
    private String notificationEmail;
    private String contactEmail;
    private Boolean requireResume;
    private Boolean autoReply;
    private Integer openingsCount;
    private Integer applicationsCount;
    private Integer viewsCount;
    private Integer savedCount;
    private String status;
    private String approvalStatus;
    private String approvalNotes;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long assignedHiringManagerId;
    private String assignedHiringManagerName;
    private LocalDateTime scheduledPublishAt;
    private LocalDateTime publishedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime pausedAt;
    private LocalDateTime closedAt;
    private String closeReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private boolean publiclyDiscoverable;
    private long reportCount;
    private List<ModerationReportResponse> reports;
}
