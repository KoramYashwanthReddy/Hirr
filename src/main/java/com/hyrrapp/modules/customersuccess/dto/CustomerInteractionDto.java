package com.hyrrapp.modules.customersuccess.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomerInteractionDto {
    private String interactionId;
    private String relationshipId;
    private Long companyId;
    private String interactionType; // CUSTOMER_MEETING, CUSTOMER_CALL, CUSTOMER_EMAIL, SUPPORT_REVIEW, BUSINESS_REVIEW, INTERNAL_REVIEW, FOLLOW_UP, GENERAL_NOTE
    private String subject;
    private String summary;
    private String internalNotes;
    private LocalDateTime occurredAt;
    private Long recordedById;
    private String recordedByName;
    private String visibility; // INTERNAL_ONLY, RESTRICTED_LEADERSHIP
    private String relatedTicketReference;
    private String relatedObjectiveId;
    private boolean followUpRequired;
    private LocalDateTime followUpDate;
    private Long followUpOwnerId;
    private LocalDateTime createdAt;
}
