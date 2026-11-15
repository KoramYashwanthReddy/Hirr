package com.hyrrapp.modules.support.technical.problem.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmRootCauseRequest {

    @NotBlank(message = "Confirmed root cause is required")
    private String confirmedRootCause;

    private String hypothesisReference;

    private String rationale;
}
