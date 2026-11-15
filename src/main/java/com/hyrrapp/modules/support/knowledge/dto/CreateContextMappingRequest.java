package com.hyrrapp.modules.support.knowledge.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class CreateContextMappingRequest {

    private String mappingId;

    @NotBlank(message = "Context ID is required")
    @Size(max = 64, message = "Context ID must not exceed 64 characters")
    private String contextId;

    @NotBlank(message = "Article ID is required")
    @Size(max = 64, message = "Article ID must not exceed 64 characters")
    private String articleId;

    @Size(max = 64, message = "Target role must not exceed 64 characters")
    private String targetRole;

    @Min(value = 1, message = "Priority weight must be at least 1")
    @Max(value = 100, message = "Priority weight must not exceed 100")
    @Builder.Default
    private int priorityWeight = 50;

    @Size(max = 256, message = "Description must not exceed 256 characters")
    private String description;
}

