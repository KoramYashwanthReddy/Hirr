package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiEndpointDocDto {
    private String id;
    private String domain;
    private String method;
    private String path;
    private String summary;
    private String description;
    private String authRequirement;
    private List<String> requiredRoles;
    private String rateLimit;
    private List<ApiParameterDocDto> parameters;
    private Map<String, Object> requestSchema;
    private String sampleRequest;
    private Map<String, Object> responseSchema;
    private String sampleResponse;
    private Map<String, String> statusCodes;
    private String version;
    private boolean deprecated;
    private boolean mutating;
}
