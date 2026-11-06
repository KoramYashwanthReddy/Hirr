package com.hyrrapp.modules.resumeintelligence.review.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveReviewRequest {
    private String notes;
    private StagedProfileData approvedData;

    public String getApprovalNotes() {
        return notes;
    }
}
