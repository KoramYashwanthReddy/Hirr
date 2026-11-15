package com.hyrrapp.modules.support.notification.dto;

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
public class UpdateTemplateRequest {

    @Size(max = 255, message = "name must not exceed 255 characters")
    private String name;

    @Size(max = 64, message = "category must not exceed 64 characters")
    private String category;

    private String channel;

    @Size(max = 500, message = "subjectTemplate must not exceed 500 characters")
    private String subjectTemplate;

    @Size(max = 255, message = "titleTemplate must not exceed 255 characters")
    private String titleTemplate;

    private String bodyTemplate;

    private List<String> variableSchema;
}

