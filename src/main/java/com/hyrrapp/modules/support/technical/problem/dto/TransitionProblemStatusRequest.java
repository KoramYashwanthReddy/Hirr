package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransitionProblemStatusRequest {

    @NotBlank(message = "Target status is required")
    private String status;

    private String rationale;
}
