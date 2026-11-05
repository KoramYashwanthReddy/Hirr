package com.hyrrapp.modules.billing.enforcement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CheckEntitlementRequest {

    @NotNull(message = "Company ID must not be null")
    private Long companyId;

    @NotBlank(message = "Feature key must not be blank")
    private String featureKey;

    @Builder.Default
    private Long requestedUnits = 1L;

    private String correlationId;
}

