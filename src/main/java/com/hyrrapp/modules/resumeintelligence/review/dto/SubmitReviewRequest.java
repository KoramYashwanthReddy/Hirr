package com.hyrrapp.modules.resumeintelligence.review.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitReviewRequest {

    @NotNull(message = "Revision number is required for optimistic concurrency check")
    private Integer revisionNumber;

    // Optional updated data in case user edits and submits simultaneously
    private StagedProfileData editedData;

    private String notes;

    public StagedProfileData getFinalData() {
        return editedData;
    }

    public String getSubmissionNotes() {
        return notes;
    }
}
