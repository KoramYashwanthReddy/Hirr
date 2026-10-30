package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TemplatePreviewRequest {

    @NotBlank(message = "Template key is required")
    private String templateKey;

    private Map<String, Object> variables;
}

