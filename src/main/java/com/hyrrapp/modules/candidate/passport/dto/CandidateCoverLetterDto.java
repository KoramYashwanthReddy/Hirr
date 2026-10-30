package com.hyrrapp.modules.candidate.passport.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.candidate.passport.entity.CandidateCoverLetter;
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
public class CandidateCoverLetterDto {

    private Long id;
    private Long userId;
    private String title;
    private String content;
    private boolean isDefault;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static CandidateCoverLetterDto fromEntity(CandidateCoverLetter entity) {
        if (entity == null) {
            return null;
        }
        return CandidateCoverLetterDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .title(entity.getTitle())
                .content(entity.getContent())
                .isDefault(entity.isDefault())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

