package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransitionInvestigationStatusRequest {

    @NotBlank(message = "Target status is required")
    private String targetStatus;

    private String transitionRationale;
}

