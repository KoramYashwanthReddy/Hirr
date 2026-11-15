package com.hyrrapp.modules.support.ticket.priority.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTicketClassificationRequest {

    private String priority;
    private String severity;
    private String urgency;
    private String customerImpact;

    @Size(max = 1000, message = "Override reason must be at most 1000 characters")
    private String priorityOverrideReason;
}

