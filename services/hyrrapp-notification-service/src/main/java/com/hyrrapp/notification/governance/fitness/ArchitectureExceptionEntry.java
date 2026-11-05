package com.hyrrapp.notification.governance.fitness;

import lombok.Builder;

import java.time.LocalDate;

@Builder
public record ArchitectureExceptionEntry(
        String exceptionId,
        String ruleId,
        String targetComponent,
        String justification,
        String compensatingControls,
        String owner,
        LocalDate approvedDate,
        LocalDate expiryDate,
        boolean active
) {
    public boolean isExpired() {
        return expiryDate != null && LocalDate.now().isAfter(expiryDate);
    }
}

