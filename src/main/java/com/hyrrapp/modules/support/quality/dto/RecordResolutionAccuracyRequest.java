package com.hyrrapp.modules.support.quality.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordResolutionAccuracyRequest {

    @NotBlank(message = "resolutionAccuracy is required")
    private String resolutionAccuracy; // ACCURATE, PARTIALLY_ACCURATE, INACCURATE, INCONCLUSIVE, NOT_APPLICABLE

    private String accuracyNotes;

    private String supportingEvidenceReference;
}

