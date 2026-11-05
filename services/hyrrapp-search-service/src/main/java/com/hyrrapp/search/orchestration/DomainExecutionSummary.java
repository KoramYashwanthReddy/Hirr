package com.hyrrapp.search.orchestration;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Truthful per-domain execution summary included in {@code UnifiedSearchResponse.domainOutcomes} (Module 23).
 * Never exposes internal stack traces, index names, or sensitive infrastructure details.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class DomainExecutionSummary {

    /**
     * Canonical entity type code (e.g. "job", "company", "candidate", "document", "content").
     */
    private String entityType;

    /**
     * Explicit domain execution state.
     */
    private DomainExecutionState state;

    /**
     * Total matching records in this domain (null when domain was skipped or failed).
     */
    private Long totalMatched;

    /**
     * Number of items returned for this domain on the current page.
     */
    private int returnedCount;

    /**
     * Execution duration in milliseconds.
     */
    private long durationMs;

    /**
     * Sanitized diagnostic message when state is not SUCCESS / SUCCESS_EMPTY.
     */
    private String diagnosticMessage;
}

