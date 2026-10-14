package com.hyrrapp.modules.integration.docs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebhookSignatureVerifyResponse {
    private boolean valid;
    private String computedSignature;
    private String providedSignature;
    private String algorithm;
    private String message;
    private int payloadByteLength;
}
