package com.hyrrapp.modules.billing.security.protection;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecretRotationResultDto {
    private String secretKey;
    private SecretValidationStatus status;
    private String keyVersion;
    private String maskedHint;
    private String rotatedBy;
    private LocalDateTime rotatedAt;
    private String message;
}
