package com.hyrrapp.modules.referral.linking.dto;

import com.hyrrapp.modules.referral.linking.model.LinkageResolutionDecision;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolveLinkageConflictRequest {

    @NotNull(message = "Resolution decision is required")
    private LinkageResolutionDecision resolutionDecision;

    private String resolutionReason;
    private String notes;
}

