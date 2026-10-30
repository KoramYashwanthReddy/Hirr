package com.hyrrapp.modules.application.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Pre-flight and post-check application eligibility response for candidate job application submissions.
 * Reflects canonical job lifecycle, publication window, deadline, dynamic form requirements,
 * active duplicate status, and 90-day cooldown policy (REC-001).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationEligibilityResponse {

    private Long jobId;
    private boolean eligible;
    private String reason;
    private boolean canReapply;
    private boolean hasActiveApplication;
    private Long existingApplicationId;
    private ApplicationStatus existingApplicationStatus;
    private boolean cooldownActive;
    private Long cooldownRemainingDays;
    private LocalDate cooldownExpiresAt;
    private Boolean requireResume;
    private Boolean candidateHasResume;
    private Long candidatePrimaryResumeId;

    // ─── MODULE 16 CANONICAL ELIGIBILITY EXTENSIONS ───
    private List<String> reasonCodes;
    private List<String> messages;
    private LocalDateTime checkedAt;
    private List<String> requirements;
    private Boolean hasDynamicForm;
    private Long formVersionId;
}
