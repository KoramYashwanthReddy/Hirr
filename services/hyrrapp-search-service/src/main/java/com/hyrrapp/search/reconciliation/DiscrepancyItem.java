package com.hyrrapp.search.reconciliation;

import com.hyrrapp.search.document.SearchEntityType;
import lombok.Builder;
import lombok.Getter;

import java.io.Serializable;

/**
 * Audit record describing a single identified discrepancy and its intended/applied repair action.
 */
@Getter
@Builder
public class DiscrepancyItem implements Serializable {

    private final String docId;
    private final SearchEntityType entityType;
    private final Long sourceId;
    private final Long tenantId;
    private final DiscrepancyType discrepancyType;
    private final ReconciliationAction intendedAction;
    private final String details;
    private final boolean repaired;
}

