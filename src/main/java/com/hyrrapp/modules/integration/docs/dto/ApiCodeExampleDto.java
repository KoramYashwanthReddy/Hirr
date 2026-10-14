package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiCodeExampleDto {
    private String language; // "curl", "javascript", "java", "python"
    private String title;
    private String description;
    private String code;
}
