package com.hyrrapp.modules.candidate.passport.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SaveReusableAnswerRequest {

    @NotBlank(message = "Question key is required")
    private String questionKey;

    @NotBlank(message = "Question label is required")
    private String questionLabel;

    @NotBlank(message = "Answer text is required")
    private String answerText;

    private String category;
}

