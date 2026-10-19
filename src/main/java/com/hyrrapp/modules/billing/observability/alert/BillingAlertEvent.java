package com.hyrrapp.modules.billing.observability.alert;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Operational alert event representing a detected incident or threshold breach in billing infrastructure.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingAlertEvent {

    private String alertId;
    private String alertName;
    private BillingAlertSeverity severity;
    private String subsystem;
    private String summary;
    private String description;
    private String triggerCondition;
    private String currentValue;
    private String runbook;
    private LocalDateTime triggeredAt;
    private LocalDateTime resolvedAt;
    private boolean resolved;
}
