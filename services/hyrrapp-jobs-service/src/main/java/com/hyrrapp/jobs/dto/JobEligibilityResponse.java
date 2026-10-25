package com.hyrrapp.jobs.dto;

import com.hyrrapp.jobs.model.JobPostingStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Machine contract response for Applications Service (Module 44) to verify
 * whether candidates may submit an application for this job.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobEligibilityResponse {
    private Long jobId;
    private Long companyId;
    private JobPostingStatus status;
    private boolean eligibleForApplication;
    private boolean deadlinePassed;
    private Instant applicationDeadline;
    private String rejectionReason;
}
