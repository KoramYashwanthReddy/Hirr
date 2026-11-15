package com.hyrrapp.modules.support.knowledge.dto;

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
public class KnowledgeCategoryDto {
    private String categoryId;
    private String slug;
    private String name;
    private String description;
    private String parentCategoryId;
    private String status;
    private int displayOrder;
    private String scopeType;
    private String scopeId;
    private long articleCount;
    private List<KnowledgeCategoryDto> children;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
