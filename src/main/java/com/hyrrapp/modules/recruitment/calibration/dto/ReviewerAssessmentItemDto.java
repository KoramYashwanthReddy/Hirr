package com.hyrrapp.modules.recruitment.calibration.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewerAssessmentItemDto {

    private Long interviewerId;
    private String interviewerName;
    private String roundName;
    private Integer rating;
    private String writtenEvidence;
    private boolean evidenceSufficient;
}
