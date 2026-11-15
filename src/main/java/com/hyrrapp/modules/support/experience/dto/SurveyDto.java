package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SurveyDto {
    private String surveyId;
    private String code;
    private String name;
    private String description;
    private String purpose;
    private String categoryScope;
    private String triggeringEvent;
    private String channel;
    private String status;
    private Integer currentVersion;
    private String defaultCsatScale;
    private String defaultCesScale;
    private String cesDirection;
    private Long createdById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<SurveyQuestionDto> questions;
    private List<SurveyVersionDto> versions;
}

