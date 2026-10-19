package com.hyrrapp.modules.billing.lifecycle;

import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancellationReversalResponseDto {
    private Long subscriptionId;
    private SubscriptionStatus status;
    private boolean autoRenew;
    private String message;
}
