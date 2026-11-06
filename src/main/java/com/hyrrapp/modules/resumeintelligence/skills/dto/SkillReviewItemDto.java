package com.hyrrapp.modules.resumeintelligence.skills.dto;

import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewStatus;
import com.hyrrapp.modules.resumeintelligence.skills.enums.SkillReviewType;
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
public class SkillReviewItemDto {

    private Long id;
    private String term;
    private String normalizedTerm;
    private String sourceType;
    private Long documentId;
    private Long candidateId;
    private SkillReviewType reviewType;
    private List<Long> suggestedSkillIds;
    private SkillReviewStatus status;
    private Long resolvedSkillId;
    private String resolvedSkillName;
    private String resolvedBy;
    private LocalDateTime resolvedAt;
    private LocalDateTime createdAt;
}

