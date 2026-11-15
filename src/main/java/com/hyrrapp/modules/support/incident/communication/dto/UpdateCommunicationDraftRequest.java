package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCommunicationDraftRequest {

    private String communicationType;

    private String title;

    private String messageBody;

    private String intendedAudience;

    private String visibility;

    private String serviceStatusImpact;

    private LocalDateTime estimatedNextUpdateAt;

    @NotBlank(message = "Change summary is required when updating a draft revision")
    private String changeSummary;
}

