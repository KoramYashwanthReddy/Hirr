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
public class SecretInventoryItemDto {
    private String configKey;
    private SecretCategory category;
    private DataClassification classification;
    private boolean required;
    private boolean configured;
    private SecretValidationStatus status;
    private String maskedHint; // e.g. "••••1234 (Length: 32)", never raw secret
    private String algorithm;
    private String keyVersion;
    private boolean encryptedAtRest;
    private LocalDateTime lastRotatedAt;
    private String safeMessage;
}
