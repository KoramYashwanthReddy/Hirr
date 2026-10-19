package com.hyrrapp.modules.recommendation.experiment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentRollbackRequest {

    @NotBlank(message = "Rollback reason is required for security and audit trail")
    private String reason;

    private String details;
}
