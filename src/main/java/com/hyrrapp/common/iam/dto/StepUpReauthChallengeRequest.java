package com.hyrrapp.common.iam.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepUpReauthChallengeRequest {
    @NotBlank(message = "Operation scope is required")
    private String operationScope;
}

