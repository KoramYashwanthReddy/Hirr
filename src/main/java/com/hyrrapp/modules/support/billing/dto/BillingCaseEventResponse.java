package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingCaseEventResponse {
    private Long id;
    private Long caseId;
    private String eventType;
    private String description;
    private String actorId;
    private String actorName;
    private String metadataJson;
    private LocalDateTime createdAt;
}

