package com.hyrrapp.modules.integration.consent.dto;

import com.hyrrapp.modules.integration.consent.model.ConsentStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsentHistoryDto {

    private Long id;
    private Long consentId;
    private Long instanceId;
    private ConsentStatus previousStatus;
    private ConsentStatus newStatus;
    private Long actorId;
    private String actorEmail;
    private String action;
    private String details;
    private String grantedScopesSnapshot;
    private LocalDateTime timestamp;
}
