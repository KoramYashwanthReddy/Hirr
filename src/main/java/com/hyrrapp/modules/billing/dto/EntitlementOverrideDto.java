package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntitlementOverrideDto {
    private Long id;
    private Long billingAccountId;
    private Long subscriptionId;
    private String featureCode;
    private String featureName;
    private EntitlementValueType valueType;
    private Boolean booleanValue;
    private Long numericValue;
    private String reason;
    private String grantedBy;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private EntitlementStatus status;
    private boolean currentlyEffective;
}
