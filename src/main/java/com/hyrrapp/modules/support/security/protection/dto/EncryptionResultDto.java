package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EncryptionResultDto {

    private String keyIdentifier;

    private String serializedEnvelope;

    private String algorithm;

    private boolean aadBound;

    private EncryptedPayloadEnvelope structuredEnvelope;
}

