package com.hyrrapp.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SseMetricsResponse {
    private int activeConnections;
    private int activeUsers;
    private long totalConnectionsEstablished;
    private long totalDisconnections;
    private long totalEventsDispatched;
    private long heartbeatsSent;
}

