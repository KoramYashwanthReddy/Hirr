package com.hyrrapp.modules.customersuccess.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCustomerInteractionRequest {

    @NotBlank(message = "interactionType is required")
    private String interactionType;

    @NotBlank(message = "subject is required")
    private String subject;

    @NotBlank(message = "summary is required")
    private String summary;

    private String internalNotes;

    private LocalDateTime occurredAt;

    private String visibility; // INTERNAL_ONLY, RESTRICTED_LEADERSHIP

    private String relatedTicketReference;

    private String relatedObjectiveId;

    @Builder.Default
    private Boolean followUpRequired = false;

    private LocalDateTime followUpDate;

    private Long followUpOwnerId;
}
