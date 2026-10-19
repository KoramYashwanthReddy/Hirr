package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriageRequestDto {
    private String priority;
    private DiscrepancyStatus status;
    private String assignedTo;
    private String assignee;
    private String notes;

    public String getAssignedTo() {
        return assignedTo != null ? assignedTo : assignee;
    }
}
