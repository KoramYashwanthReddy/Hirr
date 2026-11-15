package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvestigationEntryRequest {

    @NotBlank(message = "Entry type is required")
    private String entryType; // OBSERVATION, HYPOTHESIS, REPRODUCTION_ATTEMPT, TEST_RESULT, FINDING, INVESTIGATION_NOTE, HANDOFF_NOTE, RESOLUTION_NOTE

    @NotBlank(message = "Summary is required")
    private String summary;

    private String details;

    @Builder.Default
    private String visibility = "INTERNAL_ONLY"; // INTERNAL_ONLY, CUSTOMER_VISIBLE
}

