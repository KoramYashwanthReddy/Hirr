package com.hyrrapp.modules.billing.exception.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EffectiveSubscriptionAccessDto {

    private Long companyId;
    private Long subscriptionId;
    private String standardStatus;
    private String effectiveStatus;

    private LocalDateTime standardGracePeriodEndDate;
    private LocalDateTime effectiveGracePeriodEndDate;

    private Integer standardSeatLimit;
    private Integer effectiveSeatLimit;

    private boolean suspensionExempt;
    private boolean accessGranted;

    private int activeExceptionCount;
    private List<SubscriptionExceptionDto> activeExceptions;

    private String explanation;
    @Builder.Default
    private boolean financialIntegrityProtected = true;
}
