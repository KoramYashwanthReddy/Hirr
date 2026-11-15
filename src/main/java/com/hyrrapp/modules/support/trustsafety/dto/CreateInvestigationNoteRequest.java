package com.hyrrapp.modules.support.trustsafety.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateInvestigationNoteRequest {

    private String noteType; // INTERNAL_NOTE, INVESTIGATION_FINDING, INTERVIEW_SUMMARY, TRIAGE_NOTE, CLOSURE_RATIONALE

    @NotBlank(message = "Note content is required")
    private String content;

    private String confidentialityLevel; // STANDARD_INTERNAL, CONFIDENTIAL, HIGHLY_RESTRICTED
}

