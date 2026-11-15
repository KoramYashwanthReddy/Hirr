package com.hyrrapp.modules.support.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
public class UpdateKnowledgeArticleRequest {

    @NotBlank(message = "Title cannot be blank")
    @Size(max = 256, message = "Title cannot exceed 256 characters")
    private String title;

    @NotBlank(message = "Summary cannot be blank")
    private String summary;

    @NotBlank(message = "Content cannot be blank")
    private String content;

    private String articleType;
    private String visibilityScope;
    private String primaryCategory;
    private List<String> tags;
    private String languageCode;

    @NotNull(message = "Expected version must be provided for concurrency protection")
    private Long expectedVersion;

    private String changeJustification;
}

