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
public class CompanyJobActivitySummaryDto {

    private Long companyId;
    private String companyName;
    private String companyDomain;
    private String verificationStatus;
    private boolean verified;
    private long totalJobs;
    private long activeJobs;
    private long draftJobs;
    private long pausedJobs;
    private long closedJobs;
    private long expiredJobs;
    private long suspendedJobs;
    private long pendingApprovalJobs;
    private long flaggedJobs;
    private Integer activeJobLimit;
    private boolean postingAllowed;
    private LocalDateTime latestJobCreatedAt;
}
