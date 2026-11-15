package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EvidenceHandlingHistoryResponse {

    private Long id;
    private Long evidenceId;
    private String evidenceReference;
    private String actionType;
    private String actorId;
    private String actorName;
    private String actorRole;
    private String reason;
    private String previousValue;
    private String newValue;
    private LocalDateTime createdAt;
}

