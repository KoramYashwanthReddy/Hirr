package com.hyrrapp.modules.support.experience.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectRepeatContactRequest {

    @NotBlank(message = "newStatus is required")
    private String newStatus; // CONFIRMED, REVISED, DISMISSED

    private String newConfidence; // CONFIRMED_REPEAT, HIGH, MEDIUM, LOW

    private Boolean isResolutionFailure;

    @NotBlank(message = "correctionReason is required")
    private String correctionReason;
}

