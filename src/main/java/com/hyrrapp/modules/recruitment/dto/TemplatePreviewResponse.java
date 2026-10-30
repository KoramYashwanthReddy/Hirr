package com.hyrrapp.modules.recruitment.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TemplatePreviewResponse {

    private String templateKey;
    private String templateName;
    private String subject;
    private String renderedBody;
}

