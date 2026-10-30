package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmployerNegotiationResponseRequest {

    @NotBlank(message = "Action is required (ACCEPT, REJECT, COUNTER)")
    private String action;

    private String reviewNotes;

    private JobOfferCreateRequest revisedOfferRequest;
}

