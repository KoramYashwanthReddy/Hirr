package com.hyrrapp.modules.integration.environment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutePromotionRequest {

    @NotNull(message = "Source environment ID is required")
    private Long sourceEnvId;

    @NotNull(message = "Target environment ID is required")
    private Long targetEnvId;

    @NotNull(message = "Instance ID is required")
    private Long instanceId;

    /**
     * Target-specific overrides (e.g. production endpoint, production webhook URL).
     * Allows environment-specific specialization during promotion.
     */
    private Map<String, Object> targetOverrides;

    /**
     * Target-specific vault credential reference.
     * Raw credentials MUST NEVER be sent here.
     */
    @Size(max = 150, message = "Credential reference cannot exceed 150 characters")
    private String targetCredentialReference;

    /**
     * Explicit confirmation flag required for promoting into Production environments.
     */
    private Boolean confirmProductionPromotion;

    @Size(max = 500, message = "Promotion notes cannot exceed 500 characters")
    private String promotionNotes;
}
