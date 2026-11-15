package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateNotificationDecisionRequest {

    @NotBlank(message = "Decision type is required")
    private String decisionType;

    @NotBlank(message = "Rationale is required")
    private String rationale;

    @NotBlank(message = "Recipient category is required")
    private String recipientCategory;

    @Builder.Default
    private String deliveryChannel = "INTERNAL_CONSOLE";
}

