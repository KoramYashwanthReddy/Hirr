package com.hyrrapp.modules.integration.logs.dto;

import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

@Builder
public record TraceNodeDto(
        String nodeId,
        String nodeType,
        String title,
        String identifier,
        String status,
        LocalDateTime timestamp,
        Long durationMs,
        String detail,
        List<TraceNodeDto> children
) {
}
