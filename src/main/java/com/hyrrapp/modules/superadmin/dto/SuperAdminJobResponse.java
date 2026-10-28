package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminJobResponse {

    private Long id;
    private String title;
    private String subtitle;
    private String company;
    private String companyDomain;
    private String location;
    private String employmentType;
    private String department;
    private String experienceLevel;
    private String applicationDeadline;
    private String notificationEmail;
    private Boolean requireResume;
    private Boolean autoReply;
    private String status;
    private Integer applicationsCount;
    private String description;
    private String salaryRange;
    private String responsibilities;
    private String postedBy;
    private Integer openingsCount;
    private String contactEmail;
    private String skills;
    private Integer viewsCount;
    private Integer savedCount;
    private Long companyId;
    private Long userId;
    private Long version;
    private String approvalStatus;
    private String approvalNotes;
    private String approvedBy;
    private LocalDateTime approvedAt;
    private String closeReason;
    private LocalDateTime closedAt;
    private LocalDateTime pausedAt;
    private LocalDateTime publishedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime scheduledPublishAt;
    private Long assignedRecruiterId;
    private String assignedRecruiterName;
    private Long assignedHiringManagerId;
    private String assignedHiringManagerName;
    private Integer flagsCount;
    private Boolean publiclyDiscoverable;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
