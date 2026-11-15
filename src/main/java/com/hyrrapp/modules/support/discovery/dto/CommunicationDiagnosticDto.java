package com.hyrrapp.modules.support.discovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CommunicationDiagnosticDto {
    private String serviceId;
    private String endpointAddress;
    private String discoveryStrategy;
    private String authStatus;
    private boolean reachable;
    private long latencyMs;
    private String failureCategory;
    private String lastVerifiedAt;
}

