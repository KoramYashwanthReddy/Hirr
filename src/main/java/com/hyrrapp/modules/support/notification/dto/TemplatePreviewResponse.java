package com.hyrrapp.modules.support.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TemplatePreviewResponse {
    private String renderedSubject;
    private String renderedTitle;
    private String renderedBody;
    private boolean valid;
    private List<String> warnings;
    private List<String> errors;
}

