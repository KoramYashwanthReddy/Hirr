package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.entity.EvaluationRecommendation;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewEvaluationResponse {
    private Long id;
    private Long interviewId;
    private Long interviewerId;
    private String interviewerName;
    private Integer technicalScore;
    private Integer communicationScore;
    private Integer problemSolvingScore;
    private Integer systemDesignScore;
    private BigDecimal overallScore;
    private EvaluationRecommendation recommendation;
    private String feedback;
    private LocalDateTime submittedAt;
    private LocalDateTime updatedAt;
}
