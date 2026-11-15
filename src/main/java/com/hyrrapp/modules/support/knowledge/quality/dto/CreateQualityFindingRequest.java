package com.hyrrapp.modules.support.knowledge.quality.dto;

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
public class CreateQualityFindingRequest {

    @NotBlank(message = "Audit ID is required")
    private String auditId;

    @NotBlank(message = "Article ID is required")
    private String articleId;

    private Integer revisionNumber;

    @NotBlank(message = "Finding category is required")
    @Size(max = 64, message = "Category must not exceed 64 characters")
    private String findingCategory;

    @NotBlank(message = "Severity is required")
    @Size(max = 32, message = "Severity must not exceed 32 characters")
    private String severity; // LOW, MEDIUM, HIGH, CRITICAL

    @NotBlank(message = "Description is required")
    private String description;

    private String evidenceReference;
    private String recommendedAction;
}

