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
public class WebhookDeveloperDocDto {
    private String overview;
    private String signatureHeader;
    private String signatureAlgorithm;
    private String exactByteEncoding;
    private Map<String, String> standardHeaders;
    private String retryPolicy;
    private int maxAttempts;
    private int connectTimeoutSeconds;
    private int requestTimeoutSeconds;
    private int maxResponsePayloadBytes;
    private String deadLetterPolicy;
    private List<WebhookEventDocDto> supportedEvents;
    private Map<String, String> verificationCodeSamples; // language -> snippet
}
