package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCommunicationDraftRequest {

    @NotNull(message = "Incident ID is required")
    private Long incidentId;

    @NotBlank(message = "Incident reference is required")
    private String incidentReference;

    @NotBlank(message = "Communication type is required")
    private String communicationType;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Message body is required")
    private String messageBody;

    @Builder.Default
    private String intendedAudience = "INTERNAL_STAFF";

    @Builder.Default
    private String visibility = "INTERNAL_ONLY";

    private String serviceStatusImpact;

    private LocalDateTime estimatedNextUpdateAt;
}

