package com.hyrrapp.modules.support.notification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplatePreviewRequest {
    private String templateId;
    private String subjectTemplate;
    private String titleTemplate;
    private String bodyTemplate;
    private Map<String, Object> sampleVariables;
}

