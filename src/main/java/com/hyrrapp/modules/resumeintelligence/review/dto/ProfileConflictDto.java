package com.hyrrapp.modules.resumeintelligence.review.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileConflictDto {
    private String fieldCategory;
    private String fieldIdentifier;
    private String profileValue;
    private String proposedValue;
    private String conflictType; // DISCREPANCY, EXISTING_RECORD_OVERLAP, POTENTIAL_DUPLICATE
    private String resolutionStrategy; // PROPOSED_OVERWRITES_PROFILE, PROFILE_PRESERVED, NEW_RECORD_APPENDED
}

