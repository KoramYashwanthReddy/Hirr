package com.hyrrapp.modules.support.security.protection.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookVerificationRequest {

    @NotBlank(message = "Payload cannot be blank")
    private String payload;

    @NotBlank(message = "Signature header cannot be blank")
    private String signatureHeader;

    private String secretKeyIdentifier;

    private String explicitSecret; // Optional, if testing custom endpoint secret

    private Long timestamp; // Optional timestamp header value for replay protection (unix seconds or millis)
}

