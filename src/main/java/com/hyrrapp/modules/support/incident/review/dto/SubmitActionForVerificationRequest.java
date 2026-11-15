package com.hyrrapp.modules.support.incident.review.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitActionForVerificationRequest {

    @NotBlank(message = "Implementation notes are required")
    private String implementationNotes;

    private String evidenceOfCompletion;
}

