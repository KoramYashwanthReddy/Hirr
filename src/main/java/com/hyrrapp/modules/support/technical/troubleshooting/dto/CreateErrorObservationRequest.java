package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateErrorObservationRequest {

    private String caseId;

    @NotBlank(message = "Category is required")
    @Size(max = 64)
    private String category;

    private Integer httpStatus;

    @Size(max = 16)
    private String httpMethod;

    @Size(max = 255)
    private String endpointTemplate;

    @Size(max = 128)
    private String correlationId;

    @NotBlank(message = "Service component is required")
    @Size(max = 128)
    private String serviceComponent;

    @NotBlank(message = "Error summary is required")
    @Size(max = 255)
    private String errorSummary;

    private String rawDetails;

    @Size(max = 64)
    private String environment;

    @Size(max = 32)
    private String severity;
}

