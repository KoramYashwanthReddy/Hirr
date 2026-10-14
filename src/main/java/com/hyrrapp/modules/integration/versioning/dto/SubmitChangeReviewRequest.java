package com.hyrrapp.modules.integration.versioning.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitChangeReviewRequest {

    @Size(max = 1000, message = "Change summary must not exceed 1000 characters")
    private String changeSummary;

    @Size(max = 1000, message = "Justification must not exceed 1000 characters")
    private String justification;

    private String expectedChecksum;
}
