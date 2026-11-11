package com.hyrrapp.modules.integration.logs.dto;

import lombok.Builder;

import java.util.List;

@Builder
public record IntegrationTraceGraphResponse(
        String eventId,
        TraceNodeDto rootEvent,
        List<TraceNodeDto> workflowNodes,
        List<TraceNodeDto> webhookNodes,
        List<TraceNodeDto> recoveryNodes,
        int totalNodes
) {
}
