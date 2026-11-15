package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaCommitmentDto {

    private SlaCommitmentType commitmentType;
    private long targetMinutes;
    private boolean businessHoursOnly;

    public void validate() {
        if (commitmentType == null) {
            throw new IllegalArgumentException("CommitmentType is required");
        }
        if (targetMinutes <= 0) {
            throw new IllegalArgumentException("Target minutes must be strictly positive (> 0)");
        }
        if (targetMinutes > 43200) { // Max 30 days sanity limit
            throw new IllegalArgumentException("Target minutes cannot exceed 43200 (30 days)");
        }
    }
}

