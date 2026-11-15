package com.hyrrapp.modules.support.experience.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitFeedbackResponseRequest {

    private String invitationToken; // Optional token if responding via tokenized invitation

    private String ticketReference;

    private String generalComment;

    private String channel; // PORTAL, EMAIL, IN_APP

    @NotEmpty(message = "answers must not be empty")
    private List<QuestionAnswerInput> answers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuestionAnswerInput {
        private String questionId;
        private String answerValue; // e.g. "5", "YES", "EXTREMELY_EASY"
        private Double numericRating; // optional explicit numeric score
        private String comment;
    }
}
