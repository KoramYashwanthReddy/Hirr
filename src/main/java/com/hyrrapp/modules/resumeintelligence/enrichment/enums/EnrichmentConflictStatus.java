package com.hyrrapp.modules.resumeintelligence.enrichment.enums;

public enum EnrichmentConflictStatus {
    UNRESOLVED,
    RESOLVED_KEEP_EXISTING,
    RESOLVED_ACCEPT_PROPOSED,
    RESOLVED_EDIT_AND_APPLY,
    DEFERRED;

    public boolean isResolved() {
        return this == RESOLVED_KEEP_EXISTING || this == RESOLVED_ACCEPT_PROPOSED || this == RESOLVED_EDIT_AND_APPLY;
    }
}

