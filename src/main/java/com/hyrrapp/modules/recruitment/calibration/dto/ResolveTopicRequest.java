package com.hyrrapp.modules.recruitment.calibration.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveTopicRequest {

    @NotBlank(message = "Resolution rationale is required")
    private String resolutionRationale;
}
