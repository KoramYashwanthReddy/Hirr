package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaPolicyResolutionRequest {

    private String ticketReference;
    private String priority;
    private String severity;
    private String categoryCode;
    private String channel;
    private String companyId;
}

