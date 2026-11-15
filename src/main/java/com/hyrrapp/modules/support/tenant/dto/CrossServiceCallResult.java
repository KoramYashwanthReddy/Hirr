package com.hyrrapp.modules.support.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrossServiceCallResult {
    private boolean authorized;
    private String contractId;
    private String callerService;
    private String targetService;
    private String operation;
    private String tenantScope;
    private String statusMessage;
    private Instant executedAt;
    private Map<String, Object> responseData;
}

