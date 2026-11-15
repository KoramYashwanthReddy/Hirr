package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionInvestigationEventResponse {
    private Long id;
    private Long investigationId;
    private Long transactionId;
    private String eventType;
    private String previousStatus;
    private String newStatus;
    private String actorId;
    private String actorName;
    private String description;
    private String metadataJson;
    private LocalDateTime createdAt;
}

