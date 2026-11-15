package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

import java.util.List;

/**
 * Health assessment of system secrets configuration without exposing secret values.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretHealthStatusDto {

    private boolean databaseConfigured;

    private boolean jwtConfigured;

    private boolean mailConfigured;

    private boolean redisConfigured;

    private boolean oauthConfigured;

    private boolean encryptionActive;

    private boolean mandatoryProductionCheckPassed;

    private String activeJwtKid;

    private String activeEncryptionKid;

    private String activeEnvironment;

    private List<String> warnings;
}

