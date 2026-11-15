package com.hyrrapp.modules.support.triage.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewClassificationRequest {
    @NotBlank(message = "decision is required (ACCEPTED, CORRECTED, REJECTED)")
    private String decision; // ACCEPTED, CORRECTED, REJECTED

    private Long correctedCategoryId;
    private String correctedCategoryName;
    private Long correctedSubcategoryId;
    private String correctedSubcategoryName;
    private String reviewNotes;
}

