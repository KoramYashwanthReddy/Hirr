package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CorrectCommunicationRequest {

    @NotBlank(message = "Correction title is required")
    private String title;

    @NotBlank(message = "Corrected message body is required")
    private String messageBody;

    @NotBlank(message = "Correction summary is required")
    private String correctionSummary;

    private String visibility;
}

