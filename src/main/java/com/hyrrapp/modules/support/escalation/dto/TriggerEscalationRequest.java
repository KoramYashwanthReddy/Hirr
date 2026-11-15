package com.hyrrapp.modules.support.escalation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TriggerEscalationRequest {

    @NotBlank(message = "Ticket reference is required")
    private String ticketReference;

    @NotNull(message = "Trigger type is required")
    private EscalationTriggerType triggerType;

    @NotBlank(message = "Trigger reason is required")
    private String reason;

    private String triggerEventId;

    private String targetOverrideType;
    private String targetOverrideId;
}

