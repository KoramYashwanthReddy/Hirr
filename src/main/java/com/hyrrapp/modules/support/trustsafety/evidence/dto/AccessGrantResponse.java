package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessGrantResponse {

    private Long id;
    private String grantReference;
    private Long investigationId;
    private String investigationReference;
    private Long evidenceId;
    private String evidenceReference;
    private Long grantedToUserId;
    private String grantedToEmail;
    private String permittedOperations;
    private String justification;
    private String grantedById;
    private String grantedByName;
    private LocalDateTime expiresAt;
    private Boolean isRevoked;
    private String revokedById;
    private String revokedByName;
    private LocalDateTime revokedAt;
    private String revocationReason;
    private Boolean isActive;
    private LocalDateTime createdAt;
}

