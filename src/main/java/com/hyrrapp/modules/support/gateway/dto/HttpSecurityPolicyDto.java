package com.hyrrapp.modules.support.gateway.dto;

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
public class HttpSecurityPolicyDto {
    private List<String> stripUntrustedHeaders;
    private List<String> preservedTraceHeaders;
    private Map<String, String> standardErrorFormat;
    private boolean ssrfProtectionEnabled;
    private List<String> blockedIpRanges;
    private List<String> allowedExternalProxySchemes;
}

