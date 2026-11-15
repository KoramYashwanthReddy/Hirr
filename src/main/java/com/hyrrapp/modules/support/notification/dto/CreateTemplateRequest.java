package com.hyrrapp.modules.support.notification.dto;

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
public class CreateTemplateRequest {

    @NotBlank(message = "templateKey is required")
    @Size(max = 100, message = "templateKey must not exceed 100 characters")
    private String templateKey;

    @NotBlank(message = "name is required")
    @Size(max = 255, message = "name must not exceed 255 characters")
    private String name;

    @NotBlank(message = "category is required")
    @Size(max = 64, message = "category must not exceed 64 characters")
    private String category;

    private String channel; // IN_APP, EMAIL, MULTI_CHANNEL

    @NotBlank(message = "subjectTemplate is required")
    @Size(max = 500, message = "subjectTemplate must not exceed 500 characters")
    private String subjectTemplate;

    @NotBlank(message = "titleTemplate is required")
    @Size(max = 255, message = "titleTemplate must not exceed 255 characters")
    private String titleTemplate;

    @NotBlank(message = "bodyTemplate is required")
    private String bodyTemplate;

    private List<String> variableSchema;

    private Long companyId;
}

