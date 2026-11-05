package com.hyrrapp.notification.dto;

import com.hyrrapp.notification.catalog.ChannelEligibilityResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Module 27: Response DTO for Channel Eligibility Evaluation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChannelEligibilityResponseDto {

    private boolean eligible;
    private boolean deferred;
    private boolean bypassApplied;
    private String channel;
    private String featureId;
    private String reasonCode;
    private String message;
    private String requiredEntitlementId;
    private Instant evaluatedAt;

    public static ChannelEligibilityResponseDto fromResult(ChannelEligibilityResult result) {
        if (result == null) {
            return null;
        }
        return ChannelEligibilityResponseDto.builder()
                .eligible(result.isEligible())
                .deferred(result.isDeferred())
                .bypassApplied(result.isBypassApplied())
                .channel(result.getChannel() != null ? result.getChannel().name() : null)
                .featureId(result.getFeatureId() != null ? result.getFeatureId().name() : null)
                .reasonCode(result.getReasonCode())
                .message(result.getMessage())
                .requiredEntitlementId(result.getRequiredEntitlementId())
                .evaluatedAt(result.getEvaluatedAt())
                .build();
    }
}

