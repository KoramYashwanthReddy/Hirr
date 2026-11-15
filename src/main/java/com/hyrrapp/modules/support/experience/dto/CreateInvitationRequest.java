package com.hyrrapp.modules.support.experience.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvitationRequest {

    @NotBlank(message = "ticketReference is required")
    private String ticketReference;

    private String surveyId;

    private Integer surveyVersion;

    private String channel; // PORTAL, EMAIL, IN_APP
}

