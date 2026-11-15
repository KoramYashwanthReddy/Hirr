package com.hyrrapp.modules.support.quality.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveQualityReviewRequest {
    private String approvalNotes;
}

