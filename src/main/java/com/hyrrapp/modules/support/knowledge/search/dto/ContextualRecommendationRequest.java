package com.hyrrapp.modules.support.knowledge.search.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContextualRecommendationRequest {

    @NotBlank(message = "Context type is required")
    private String contextType; // e.g. TICKET_CREATION, HELP_CENTER_SEARCH, ARTICLE_DETAIL

    private String categoryId;

    @Size(max = 256, message = "Subject must not exceed 256 characters")
    private String subject;

    @Size(max = 2000, message = "Description must not exceed 2000 characters")
    private String description;

    @Builder.Default
    private int limit = 5;
}

