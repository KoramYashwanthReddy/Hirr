package com.hyrrapp.modules.candidate.interviewprep.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrepTemplateDto {
    private Long id;
    private String title;
    private String description;
    private String category;
    private boolean isSystemTemplate;
    private String templateItemsJson;
}

