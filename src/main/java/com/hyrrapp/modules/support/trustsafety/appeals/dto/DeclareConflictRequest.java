package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeclareConflictRequest {

    @NotBlank(message = "Conflict category is required")
    private String conflictCategory; // PRIOR_INVOLVEMENT, PERSONAL_RELATIONSHIP, ORGANIZATIONAL_AFFILIATION, PREVIOUS_DECISION_MAKER, OTHER

    @NotBlank(message = "Conflict description is required")
    private String conflictDescription;
}

