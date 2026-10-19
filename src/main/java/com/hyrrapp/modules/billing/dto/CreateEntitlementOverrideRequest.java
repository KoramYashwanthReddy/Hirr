package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entitlement.EntitlementValueType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateEntitlementOverrideRequest {

    @NotNull(message = "billingAccountId is required")
    private Long billingAccountId;

    private Long subscriptionId;

    @NotBlank(message = "featureCode is required")
    private String featureCode;

    private String featureName;

    @NotNull(message = "valueType is required")
    private EntitlementValueType valueType;

    private Boolean booleanValue;
    private Long numericValue;

    @NotBlank(message = "reason is required")
    private String reason;

    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
}
