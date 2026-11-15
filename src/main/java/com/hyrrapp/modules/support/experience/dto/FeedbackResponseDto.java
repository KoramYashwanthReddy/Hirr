package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedbackResponseDto {
    private String responseId;
    private String invitationId;
    private String ticketReference;
    private Long ticketId;
    private Long customerId;
    private String customerEmail;
    private String customerName;
    private String companyId;
    private String companyName;
    private String surveyId;
    private Integer surveyVersion;
    private Double rawCsatScore;
    private Double normalizedCsatScore;
    private Double rawCesScore;
    private Double normalizedCesScore;
    private String cesDirection;
    private String generalComment;
    private String sentiment;
    private String channel;
    private LocalDateTime submittedAt;
    private LocalDateTime createdAt;
    private List<QuestionResponseDto> questionResponses;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuestionResponseDto {
        private String questionId;
        private String questionText;
        private String questionType;
        private String dimension;
        private String answerValue;
        private Double numericScore;
        private Double normalizedScore;
        private String textComment;
    }
}

