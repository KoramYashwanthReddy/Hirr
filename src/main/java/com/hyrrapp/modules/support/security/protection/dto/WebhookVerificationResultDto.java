package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WebhookVerificationResultDto {

    private boolean valid;

    private String reason;

    private String signatureAlgorithm;

    private boolean timestampValid;

    private boolean timingSafe;
}

