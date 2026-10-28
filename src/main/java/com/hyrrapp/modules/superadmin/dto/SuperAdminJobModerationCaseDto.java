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
public class SuperAdminJobModerationCaseDto {

    private Long reportId;
    private String reportCode;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private String reporter;
    private String reason;
    private String details;
    private String evidence;
    private String status;
    private String assignedTo;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
