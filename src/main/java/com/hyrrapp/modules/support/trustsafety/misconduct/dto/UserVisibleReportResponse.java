package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserVisibleReportResponse {

    private Long id;
    private String reportReference;
    private String reportType;
    private String reportCategory;
    private String targetType;
    private Long targetId;
    private String targetName;
    private String description;
    private LocalDateTime incidentDate;
    private String incidentContext;
    private String userVisibleStatus; // RECEIVED, UNDER_REVIEW, INFORMATION_REQUESTED, RESOLVED, CLOSED
    private String safeClosureSummary;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<ReportInfoRequestResponse> pendingInfoRequests;
}

