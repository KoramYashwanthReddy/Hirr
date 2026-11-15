package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateHypothesisRequest {

    @NotBlank(message = "Evaluation status is required")
    private String status;

    private String decisionRationale;
}
