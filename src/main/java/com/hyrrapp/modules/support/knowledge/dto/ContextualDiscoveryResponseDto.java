package com.hyrrapp.modules.support.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContextualDiscoveryResponseDto {
    private String contextId;
    private String userRole;
    private List<ContextualArticleMatchDto> matchedArticles;
    private boolean isFallback;
    private String fallbackReason;
    private int totalMatches;
}

