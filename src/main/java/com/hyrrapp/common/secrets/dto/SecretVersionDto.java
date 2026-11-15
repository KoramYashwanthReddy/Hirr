package com.hyrrapp.common.secrets.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretVersionDto {
    private Long id;
    private String secretKey;
    private Integer versionNumber;
    private String maskedPreview;
    private String state; // ACTIVE, RETIRING, RETIRED, REVOKED
    private Instant activatedAt;
    private Instant retirementGraceExpiresAt;
    private Instant retiredAt;
    private Instant revokedAt;
    private String createdBy;
}

