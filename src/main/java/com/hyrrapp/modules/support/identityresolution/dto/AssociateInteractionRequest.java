package com.hyrrapp.modules.support.identityresolution.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssociateInteractionRequest {
    @NotBlank(message = "interactionType is required (LIVE_CHAT, EMAIL_THREAD)")
    private String interactionType;

    @NotBlank(message = "interactionReference is required")
    private String interactionReference;

    @NotBlank(message = "targetTicketReference is required")
    private String targetTicketReference;

    private String associationReason;
}

