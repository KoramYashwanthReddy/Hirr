package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EncryptionKeyMetadataDto {

    private Long id;

    private String keyIdentifier;

    private String algorithm;

    private Integer keyLengthBits;

    private String status;

    private String keyChecksum; // SHA-256 integrity checksum only, no key material

    private String purpose;

    private OffsetDateTime activatedAt;

    private OffsetDateTime retainedUntil;

    private OffsetDateTime retiredAt;

    private String createdBy;

    private OffsetDateTime createdAt;
}

