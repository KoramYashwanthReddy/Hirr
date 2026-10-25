package com.hyrrapp.interview.dto;

import com.hyrrapp.interview.entity.EvaluationRecommendation;
import com.hyrrapp.interview.entity.EvaluationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InterviewEvaluationResponse {

    private Long id;
    private Long interviewId;
    private Long interviewerId;
    private String interviewerName;
    private String interviewerEmail;
    private EvaluationStatus evaluationStatus;
    private Integer technicalScore;
    private Integer communicationScore;
    private Integer problemSolvingScore;
    private Integer systemDesignScore;
    private BigDecimal overallScore;
    private EvaluationRecommendation recommendation;
    private String feedback;
    private String strengths;
    private String areasOfImprovement;
    private LocalDateTime submittedAt;
    private LocalDateTime updatedAt;
}
