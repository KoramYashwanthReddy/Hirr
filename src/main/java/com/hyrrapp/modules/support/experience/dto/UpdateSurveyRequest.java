package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateSurveyRequest {
    private String name;
    private String description;
    private String purpose;
    private String categoryScope;
    private String triggeringEvent;
    private String channel;
    private String status;
    private String defaultCsatScale;
    private String defaultCesScale;
    private String cesDirection;
    private List<CreateQuestionRequest> questions;
}

