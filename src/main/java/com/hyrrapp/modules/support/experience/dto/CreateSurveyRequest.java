package com.hyrrapp.modules.support.experience.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSurveyRequest {

    @NotBlank(message = "name is required")
    private String name;

    private String code;

    private String description;

    private String purpose; // POST_RESOLUTION, ONBOARDING, CSAT_PULSE, GENERAL

    private String categoryScope; // ALL, TECHNICAL, BILLING

    private String triggeringEvent; // TICKET_RESOLVED, TICKET_CLOSED, MANUAL

    private String channel; // PORTAL, EMAIL, IN_APP

    private String defaultCsatScale; // FIVE_POINT, SEVEN_POINT, NUMERIC_10

    private String defaultCesScale; // SEVEN_POINT, FIVE_POINT

    private String cesDirection; // HIGHER_IS_EASIER, HIGHER_IS_MORE_EFFORT

    private List<CreateQuestionRequest> questions;
}

