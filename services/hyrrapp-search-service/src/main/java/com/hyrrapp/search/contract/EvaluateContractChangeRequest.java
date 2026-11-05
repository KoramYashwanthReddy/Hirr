package com.hyrrapp.search.contract;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload to evaluate the compatibility impact of a proposed contract change.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateContractChangeRequest {
    private String targetType; // "API" or "EVENT"
    private String targetIdentifier; // e.g. "POST /api/v1/search" or "husp.events.jobs.v1"
    private String changeType; // "ADD_FIELD", "REMOVE_FIELD", "RENAME_FIELD", "CHANGE_TYPE", "TIGHTEN_VALIDATION", "CHANGE_SEMANTICS"
    private String fieldName;
    private Boolean isOptional;
}

