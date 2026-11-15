package com.hyrrapp.modules.support.incident.escalation.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcknowledgeEscalationRequest {

    private String acknowledgementNote;
}

