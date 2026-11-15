package com.hyrrapp.modules.support.trustsafety.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateAllegationStatusRequest {

    @NotBlank(message = "Allegation status is required")
    private String allegationStatus; // UNVERIFIED, UNDER_REVIEW, SUBSTANTIATED, UNSUBSTANTIATED, REFUTED

    private String supportingEvidenceNotes;

    private String contradictingEvidenceNotes;

    private String investigatorConclusion;
}

