package com.hyrrapp.modules.billing.checkout;

import com.hyrrapp.modules.billing.entity.PaymentProviderType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CheckoutFilterCriteria {

    private Long billingAccountId;
    private Long userId;
    private Long companyId;
    private CheckoutStatus status;
    private CheckoutOperationType operationType;
    private PaymentProviderType provider;
    private String searchReference;
    private LocalDateTime fromDate;
    private LocalDateTime toDate;
}
