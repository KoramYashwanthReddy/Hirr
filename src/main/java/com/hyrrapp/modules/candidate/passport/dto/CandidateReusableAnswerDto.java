package com.hyrrapp.modules.candidate.passport.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.candidate.passport.entity.CandidateReusableAnswer;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateReusableAnswerDto {

    private Long id;
    private Long userId;
    private String questionKey;
    private String questionLabel;
    private String answerText;
    private String category;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static CandidateReusableAnswerDto fromEntity(CandidateReusableAnswer entity) {
        if (entity == null) {
            return null;
        }
        return CandidateReusableAnswerDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .questionKey(entity.getQuestionKey())
                .questionLabel(entity.getQuestionLabel())
                .answerText(entity.getAnswerText())
                .category(entity.getCategory())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

