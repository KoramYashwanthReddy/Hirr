package com.hyrrapp.modules.support.reply.ai.dto;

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
public class AiReplyDraftResponse {
    private String draftId;
    private String ticketReference;
    private String draftContent;
    private String refinementType;
    private String status;
    private List<String> referencedArticleIds;
    private boolean aiAssisted;
    private long executionTimeMs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

