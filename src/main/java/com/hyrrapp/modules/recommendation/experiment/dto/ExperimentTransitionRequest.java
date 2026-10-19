package com.hyrrapp.modules.recommendation.experiment.dto;

import com.hyrrapp.modules.recommendation.experiment.model.ExperimentLifecycleAction;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExperimentTransitionRequest {

    @NotNull(message = "Action is required")
    private ExperimentLifecycleAction action;

    private String reason;
    private String details;
}
