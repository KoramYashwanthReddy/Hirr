package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiDocumentationDto {
    private String key;
    private String title;
    private String subtitle;
    private String calloutTitle;
    private String calloutMessage;
    private String baseUrl;
    private String authType;
    private String responseFormat;
    private String curlExample;
    private String jsonExample;
    private List<QuickStartStep> quickStartSteps;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class QuickStartStep {
        private int stepNumber;
        private String title;
        private String description;
    }
}
