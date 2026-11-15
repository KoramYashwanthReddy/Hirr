package com.hyrrapp.common.operations.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveAssessmentRequest {
    private String decision; // APPROVED or REJECTED
    private String notes;
    private String reviewerNotes; // alias

    public String resolveNotes() {
        if (notes != null && !notes.isBlank()) return notes;
        return reviewerNotes;
    }
}
