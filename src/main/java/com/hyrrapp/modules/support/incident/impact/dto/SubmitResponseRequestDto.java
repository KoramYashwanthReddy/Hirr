package com.hyrrapp.modules.support.incident.impact.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitResponseRequestDto {

    @NotBlank(message = "Response summary is required")
    private String responseSummary;

    @Builder.Default
    private Boolean markCompleted = true;
}

