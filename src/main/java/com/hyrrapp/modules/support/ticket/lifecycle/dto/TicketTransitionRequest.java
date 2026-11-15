package com.hyrrapp.modules.support.ticket.lifecycle.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketTransitionRequest {
    @NotBlank(message = "targetStatus is required")
    private String targetStatus;

    // Concurrency control fields
    private String expectedCurrentStatus;
    private Long expectedVersion;

    // Reason & documentation fields
    private String reason;
    private String resolutionSummary;

    // Administrative override flag
    private Boolean adminOverride;
}

