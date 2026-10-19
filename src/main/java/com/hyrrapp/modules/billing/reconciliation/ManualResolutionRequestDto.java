package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ManualResolutionRequestDto {
    private String action; // RESOLVE, ESCALATE, IGNORE
    private String resolutionNotes;
    private String assignedTo;
}
