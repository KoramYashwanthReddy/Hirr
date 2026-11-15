package com.hyrrapp.modules.support.incident.communication.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateServiceStatusRequest {

    private Long incidentId;

    private String incidentReference;

    @NotBlank(message = "Service name is required")
    private String serviceName;

    private String serviceDisplayName;

    @NotBlank(message = "Status is required")
    private String currentStatus;

    private String statusSummary;

    private String visibility;
}

