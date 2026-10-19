package com.hyrrapp.modules.billing.security.protection;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecretRotationRequest {
    private String secretKey;
    private String newSecretValue;
    private String reason;
}
