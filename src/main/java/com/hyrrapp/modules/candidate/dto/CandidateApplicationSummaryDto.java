package com.hyrrapp.modules.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateApplicationSummaryDto {

    private Long applicationId;
    private Long jobId;
    private String jobTitle;
    private Long companyId;
    private String companyName;
    private String location;
    private String employmentType;
    private LocalDate appliedDate;
    private ApplicationStatus status;
    private String milestoneStage;

    // Interview summary (only non-sensitive schedule details)
    private Boolean hasUpcomingInterview;
    private LocalDateTime upcomingInterviewScheduledAt;
    private String upcomingInterviewType;

    // Offer indicator (only non-sensitive state, e.g. extended or accepted)
    private Boolean offerExtended;
    private String offerStatus;

    // Withdrawal status
    private Boolean isWithdrawn;
    private LocalDateTime withdrawnAt;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

