package com.hyrrapp.modules.support.security.protection.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KeyRotationRequest {

    @NotBlank(message = "Key category cannot be blank")
    private String keyCategory; // JWT_SIGNING_KEY, APP_ENCRYPTION_KEY, SERVICE_CREDENTIAL, WEBHOOK_SECRET

    private String targetIdentifier; // Optional identifier of specific key/service/endpoint

    @Builder.Default
    private Integer gracePeriodDays = 7;
}

