package com.hyrrapp.modules.candidate.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnalyticsDrillDownItemDto {
    private Long applicationId;
    private String jobTitle;
    private String companyName;
    private String location;
    private String employmentType;
    private String status;
    private LocalDateTime appliedAt;
    private LocalDateTime updatedAt;
    private long daysSinceApplied;
    private Double daysToFirstResponse;
    private int interviewCount;
    private boolean hasOffer;
    private String offerStatus;
}

