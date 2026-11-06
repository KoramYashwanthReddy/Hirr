package com.hyrrapp.modules.resumeintelligence.enrichment.enums;

public enum EnrichmentOperationStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    COMPLETED_WITH_CONFLICTS,
    FAILED;

    public boolean isTerminal() {
        return this == COMPLETED || this == COMPLETED_WITH_CONFLICTS || this == FAILED;
    }
}

