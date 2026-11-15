package com.hyrrapp.modules.support.billing.dto;

import lombok.*;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BillingCommunicationResponse {
    private Long id;
    private Long caseId;
    private String senderType;
    private String senderId;
    private String senderName;
    private String messageText;
    private Boolean isVisibleToCustomer;
    private LocalDateTime createdAt;
}

