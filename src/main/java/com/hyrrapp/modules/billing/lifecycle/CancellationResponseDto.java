package com.hyrrapp.modules.billing.lifecycle;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancellationResponseDto {
    private String cancellationRef;
    private Long subscriptionId;
    private SubscriptionStatus status;
    private CancellationType cancellationType;
    private LocalDateTime scheduledEffectiveDate;
    private boolean immediate;
    private boolean accessEntitled;
    private String message;
}
