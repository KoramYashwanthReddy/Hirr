package com.hyrrapp.modules.evaluation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluationReopenRequest {

    @NotBlank(message = "Reopening reason is required for compliance audit")
    private String reason;
}

