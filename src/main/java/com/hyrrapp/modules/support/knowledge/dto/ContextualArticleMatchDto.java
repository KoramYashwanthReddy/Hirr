package com.hyrrapp.modules.support.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContextualArticleMatchDto {
    private KnowledgeArticleDto article;
    private int relevanceScore;
    private String matchReason;
    private String mappingId;
}

