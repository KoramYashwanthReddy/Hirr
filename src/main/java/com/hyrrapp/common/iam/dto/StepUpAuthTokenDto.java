package com.hyrrapp.common.iam.dto;

import lombok.*;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StepUpAuthTokenDto {
    private String authToken;
    private Long userId;
    private String userEmail;
    private String operationScope;
    private Instant verifiedAt;
    private Instant expiresAt;
    private Integer validitySeconds;
}

