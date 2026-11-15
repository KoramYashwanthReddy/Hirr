package com.hyrrapp.modules.support.security.protection.dto;

import lombok.*;

import java.time.OffsetDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KeyRotationStatusDto {

    private String rotationId;

    private String keyCategory;

    private String previousKeyIdentifier;

    private String newKeyIdentifier;

    private String status;

    private Integer recordsMigrated;

    private Integer recordsFailed;

    private String initiatedBy;

    private OffsetDateTime initiatedAt;

    private OffsetDateTime completedAt;

    private String errorMessage;
}

