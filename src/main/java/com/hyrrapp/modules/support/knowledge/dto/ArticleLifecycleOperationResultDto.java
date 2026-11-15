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
public class ArticleLifecycleOperationResultDto {
    private String articleId;
    private String slug;
    private String previousState;
    private String currentState;
    private String actor;
    private LocalDateTime timestamp;
    private String message;
}

