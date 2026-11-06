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
public class SaveReviewDraftRequest {

    @NotNull(message = "Revision number is required for optimistic concurrency check")
    private Integer revisionNumber;

    @NotNull(message = "Edited profile data is required")
    private StagedProfileData editedData;

    private String notes;
}
