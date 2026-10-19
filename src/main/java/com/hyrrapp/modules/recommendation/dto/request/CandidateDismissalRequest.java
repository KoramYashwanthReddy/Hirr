package com.hyrrapp.modules.recommendation.dto.request;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload for recruiter candidate recommendation dismissal (Module 17).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateDismissalRequest {

    /**
     * Categorized reason for dismissal (e.g. NOT_A_FIT, LOCATION_MISMATCH, OVERQUALIFIED, SALARY_MISMATCH, ALREADY_REVIEWED).
     */
    private String reason;

    /**
     * Optional job requisition context associated with this dismissal.
     */
    private Long jobId;

    /**
     * Optional internal recruiter notes for why candidate was dismissed.
     */
    @Size(max = 500, message = "Dismissal notes must not exceed 500 characters")
    private String notes;
}
