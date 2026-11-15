package com.hyrrapp.common.secrets.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RotateCredentialResultDto {
    private String rotationId;
    private String secretKey;
    private Integer previousVersion;
    private Integer activeVersion;
    private String status;
    private String newMaskedPreview;
    private Instant overlapGraceExpiresAt;
    private String message;
}

