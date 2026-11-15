package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChangeSensitivityRequest {

    @NotBlank(message = "New sensitivity level is required")
    private String newSensitivityLevel; // STANDARD_INTERNAL, CONFIDENTIAL, HIGHLY_RESTRICTED

    @NotBlank(message = "Reason for changing sensitivity classification is required")
    private String reason;
}

