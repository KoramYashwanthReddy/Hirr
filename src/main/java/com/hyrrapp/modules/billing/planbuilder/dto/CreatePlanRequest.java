package com.hyrrapp.modules.billing.planbuilder.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreatePlanRequest {

    @NotBlank(message = "Plan code is required")
    @Size(max = 100, message = "Plan code must not exceed 100 characters")
    private String code;

    @NotBlank(message = "Plan name is required")
    @Size(max = 150, message = "Plan name must not exceed 150 characters")
    private String name;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Audience is required")
    private PlanAudience audience;

    @NotNull(message = "Billing interval is required")
    private BillingInterval billingInterval;

    @NotNull(message = "Price is required")
    @PositiveOrZero(message = "Price must be greater than or equal to 0")
    private BigDecimal price;

    @Builder.Default
    private String currency = "INR";

    @Builder.Default
    private Integer trialPeriodDays = 0;
}

