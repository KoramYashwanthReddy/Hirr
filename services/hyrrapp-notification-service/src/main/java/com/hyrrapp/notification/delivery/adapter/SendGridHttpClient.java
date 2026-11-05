package com.hyrrapp.notification.delivery.adapter;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 44: HTTP client abstraction for SendGrid API communication.
 */
public interface SendGridHttpClient {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    class SendGridHttpResponse {
        private int statusCode;
        @Builder.Default
        private Map<String, String> headers = new LinkedHashMap<>();
        private String responseBody;
    }

    SendGridHttpResponse sendMail(
            String endpointUrl,
            String apiKey,
            String jsonPayload,
            Map<String, String> customHeaders,
            int connectTimeoutMs,
            int readTimeoutMs
    ) throws Exception;
}

