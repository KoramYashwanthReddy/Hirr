package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UpdateScheduleRequest {

    @NotNull(message = "Interval unit is required")
    private BillingIntervalUnit intervalUnit;

    @NotNull(message = "Interval count is required")
    @Min(value = 1, message = "Interval count must be at least 1")
    @Max(value = 365, message = "Interval count exceeds maximum allowed")
    private Integer intervalCount;

    @Min(value = 1, message = "Anchor day must be between 1 and 31")
    @Max(value = 31, message = "Anchor day must be between 1 and 31")
    private Integer anchorDay;
}
