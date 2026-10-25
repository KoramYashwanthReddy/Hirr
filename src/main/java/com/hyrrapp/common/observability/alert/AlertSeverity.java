package com.hyrrapp.common.observability.alert;

public enum AlertSeverity {
    SEV_1_CRITICAL,     // Critical business or security impact; immediate page
    SEV_2_MAJOR,        // Major degradation of an important capability; urgent remediation
    SEV_3_MODERATE,     // Limited or localized operational issue; working hours fix
    SEV_4_INFORMATIONAL // Diagnostic or low-priority telemetry event
}
