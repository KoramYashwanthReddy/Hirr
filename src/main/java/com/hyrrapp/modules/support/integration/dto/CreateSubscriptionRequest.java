package com.hyrrapp.modules.support.integration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSubscriptionRequest {

    private String integrationId;

    @NotBlank(message = "destinationUrl is required")
    private String destinationUrl;

    @NotEmpty(message = "selectedEventTypes cannot be empty")
    private List<String> selectedEventTypes;

    private String contractVersion;
}
