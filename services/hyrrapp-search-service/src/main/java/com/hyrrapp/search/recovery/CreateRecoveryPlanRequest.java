package com.hyrrapp.search.recovery;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRecoveryPlanRequest {

    /**
     * Managed index family to recover (JOB, CANDIDATE, COMPANY, DOCUMENT).
     */
    @NotBlank(message = "Index family is required")
    private String family;

    /**
     * Recovery scenario type (e.g. INDEX_ACCIDENTAL_DELETION, INDEX_CORRUPTION).
     */
    @NotNull(message = "Recovery scenario is required")
    private SearchRecoveryScenario scenario;

    /**
     * Optional custom target physical recovery index name.
     */
    private String customRecoveryIndexName;
}

