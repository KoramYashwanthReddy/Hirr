package com.hyrrapp.governance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SystemHealthResponse {
    private String status; // UP, DEGRADED, DOWN
    private String version;
    private long uptimeSeconds;
    private LocalDateTime timestamp;
    private Map<String, Object> components;
    private Map<String, Object> memoryStats;
}
