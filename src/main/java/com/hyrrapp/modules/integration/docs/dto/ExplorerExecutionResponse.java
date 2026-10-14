package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExplorerExecutionResponse {
    private int status;
    private String statusText;
    private long durationMs;
    private Map<String, String> headers;
    private Object responseBody;
    private int redactedCount;
    private boolean error;
    private String errorMessage;
}
