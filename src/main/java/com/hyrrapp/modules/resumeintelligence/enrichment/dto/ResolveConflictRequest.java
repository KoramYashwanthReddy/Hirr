package com.hyrrapp.modules.resumeintelligence.enrichment.dto;

import com.hyrrapp.modules.resumeintelligence.enrichment.enums.ConflictResolutionAction;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResolveConflictRequest {
    private ConflictResolutionAction action;
    private String customValue;
    private String notes;
    private String resolutionNotes;

    public String getResolutionNotes() {
        return resolutionNotes != null ? resolutionNotes : notes;
    }
}
