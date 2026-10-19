package com.hyrrapp.modules.billing.usage;

public enum ReconciliationDiscrepancyType {
    LATE_USAGE_DETECTED,
    USAGE_COUNT_MISMATCH,
    ROLLOVER_MISMATCH,
    OVERAGE_MISMATCH,
    STUCK_JOB
}
