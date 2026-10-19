package com.hyrrapp.modules.billing.dto.tax;

import com.hyrrapp.modules.billing.entity.TaxJurisdictionType;
import com.hyrrapp.modules.billing.entity.TaxSourcingRule;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxJurisdictionDto {

    private Long id;

    @NotBlank(message = "Jurisdiction code is required")
    private String jurisdictionCode;

    @NotBlank(message = "Country code is required")
    private String countryCode;

    private String stateRegionCode;

    @NotBlank(message = "Jurisdiction name is required")
    private String name;

    @NotNull(message = "Jurisdiction type is required")
    private TaxJurisdictionType jurisdictionType;

    @NotNull(message = "Sourcing rule is required")
    private TaxSourcingRule sourcingRule;

    @Builder.Default
    private String defaultCurrency = "INR";

    @Builder.Default
    private Boolean reverseChargeSupported = false;

    @Builder.Default
    private String status = "ACTIVE";

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
