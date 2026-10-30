package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidateOfferResponseRequest {

    @NotNull(message = "accepted field is required")
    private Boolean accepted;

    private String declineReason;

    @Builder.Default
    private Boolean termsAcknowledged = true;
}

