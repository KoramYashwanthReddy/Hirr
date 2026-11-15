package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewRepeatAnalysisRequest {

    @NotBlank(message = "Review notes are required")
    private String reviewNotes;

    private String proposedAction; // MONITOR, INITIATE_INVESTIGATION, NO_ACTION
}

