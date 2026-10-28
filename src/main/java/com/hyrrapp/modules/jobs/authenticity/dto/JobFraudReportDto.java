package com.hyrrapp.modules.jobs.authenticity.dto;

import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportCategory;
import com.hyrrapp.modules.jobs.authenticity.enums.JobFraudReportStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobFraudReportDto {
    private Long id;
    private String reportCode;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private Long reporterUserId;
    private String reporterEmail;
    private JobFraudReportCategory category;
    private String description;
    private String evidenceUrl;
    private JobFraudReportStatus status;
    private String assignedTo;
    private String resolutionCategory;
    private String reviewerNotes;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
