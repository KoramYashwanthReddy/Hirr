package com.hyrrapp.modules.support.ai.provider;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiRawRequest {
    private String requestId;
    private String operationType;
    private String prompt;
    private String systemInstruction;
    private String modelIdentifier;
    private Integer maxTokens;
    private Double temperature;
    private Integer timeoutMs;
    private Map<String, Object> parameters;
}

