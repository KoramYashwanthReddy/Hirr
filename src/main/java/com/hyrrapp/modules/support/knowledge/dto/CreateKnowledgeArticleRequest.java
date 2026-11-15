package com.hyrrapp.modules.support.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateKnowledgeArticleRequest {

    private String articleId;

    @NotBlank(message = "Title cannot be blank")
    @Size(max = 256, message = "Title cannot exceed 256 characters")
    private String title;

    @NotBlank(message = "Summary cannot be blank")
    private String summary;

    @NotBlank(message = "Content cannot be blank")
    private String content;

    @Builder.Default
    private String articleType = "GENERAL_GUIDE";

    @Builder.Default
    private String visibilityScope = "INTERNAL_SUPPORT";

    @Builder.Default
    private String scopeType = "GLOBAL";

    private String scopeId;

    @Builder.Default
    private String primaryCategory = "GENERAL";

    private List<String> tags;

    @Builder.Default
    private String languageCode = "en";

    @Builder.Default
    private boolean publishImmediately = false;
}

