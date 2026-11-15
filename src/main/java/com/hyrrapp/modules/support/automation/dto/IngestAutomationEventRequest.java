package com.hyrrapp.modules.support.automation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestAutomationEventRequest {

    @NotBlank(message = "triggerType is required")
    private String triggerType;

    @NotBlank(message = "eventId is required for idempotent deduplication")
    private String eventId;

    @NotBlank(message = "targetEntityReference is required (e.g. ticket publicReference)")
    private String targetEntityReference;

    private String companyId;
    private String correlationId;
    private Integer chainDepth;
}

