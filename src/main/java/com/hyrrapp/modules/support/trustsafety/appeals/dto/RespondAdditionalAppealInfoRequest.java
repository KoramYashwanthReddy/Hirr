package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RespondAdditionalAppealInfoRequest {

    @NotBlank(message = "Response details are required")
    private String responseDetails;

    private String additionalEvidenceReferences;
}

