package com.hyrrapp.common.secrets.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretMetadataDto {
    private Long id;
    private String secretKey;
    private String category;
    private String description;
    private Integer activeVersion;
    private String status;
    private Integer rotationIntervalDays;
    private Instant lastRotatedAt;
    private Instant nextRotationDue;
    private String activeMaskedPreview;
    private Integer versionCount;
}

