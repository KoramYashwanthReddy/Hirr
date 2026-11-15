package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LinkInvestigationRequest {

    @NotNull(message = "Investigation ID is required")
    private Long investigationId;

    private String investigationReference;

    private Long module72InvestigationId;

    private String linkReason;
}

