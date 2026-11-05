package com.hyrrapp.search.analytics;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Payload for recording an anonymized, privacy-safe search interaction event (Module 56).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordSearchInteractionRequest {

    private SearchAnalyticsEventType eventType;
    private String domain;
    private String sessionRef;
    private Integer resultCount;
    private Long latencyMs;
    private Integer appliedFilterCount;
    private Boolean isZeroResult;
    private Boolean isRefinement;
}

