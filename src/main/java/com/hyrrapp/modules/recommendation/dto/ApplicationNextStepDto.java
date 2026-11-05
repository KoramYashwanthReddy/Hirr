package com.hyrrapp.modules.recommendation.dto;

import com.hyrrapp.modules.recommendation.enums.CandidateActionPriority;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Concrete next-step recommendation for a candidate's specific job application (Module 31).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationNextStepDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long applicationId;
    private Long jobId;
    private String jobTitle;
    private String companyName;
    private String applicationStatus;
    private String currentStageName;
    private String suggestedAction;
    private CandidateActionPriority priority;
    private String guidanceNotes;
    private LocalDateTime interviewScheduledAt;
    private LocalDateTime offerExpiresAt;
    private LocalDateTime lastStatusUpdate;
    private String actionUrl;
}

