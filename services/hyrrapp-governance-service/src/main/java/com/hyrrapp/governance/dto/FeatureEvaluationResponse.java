package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureEvaluationResponse {
    private String flagKey;
    private boolean enabled;
    private String reason; // "FLAG_DISABLED", "GLOBAL_ENABLED", "ROLLOUT_MATCH", "ROLLOUT_MISMATCH", "FLAG_NOT_FOUND"
    private Long version;
}
