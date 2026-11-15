package com.hyrrapp.modules.support.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContextMappingDto {
    private String mappingId;
    private String contextId;
    private String articleId;
    private String articleTitle;
    private String articleSlug;
    private String articleType;
    private String targetRole;
    private int priorityWeight;
    private boolean active;
    private String description;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

