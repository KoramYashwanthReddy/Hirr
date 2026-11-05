package com.hyrrapp.billing.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionResponseDto {
    private Long id;
    private Long companyId;
    private String planCode;
    private String planName;
    private Integer planVersion;
    private String status;

    @JsonProperty("isEntitled")
    private boolean isEntitled;

    private int priceInr;
    private String billingCycle;
    private LocalDateTime currentPeriodStart;
    private LocalDateTime currentPeriodEnd;
    private LocalDateTime trialStart;
    private LocalDateTime trialEnd;
    private LocalDateTime cancelRequestedAt;
    private LocalDateTime cancelEffectiveAt;
    private String cancellationReason;
    private boolean autoRenew;
    private String billingProvider;
    private int jobPostingLimit;
    private boolean featuredAllowed;
    private boolean aiMatchingAllowed;
    private Long version;
}

