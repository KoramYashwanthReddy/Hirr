package com.hyrrapp.modules.billing.planbuilder.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanConfigurationDto {
    private Long planId;
    private String planCode;
    private String planName;
    private String description;
    private PlanAudience audience;
    private BillingInterval billingInterval;
    private BigDecimal price;
    private String currency;
    private PlanStatus status;
    private Long version;
    private Long activeVersionId;
    private Integer currentVersionNumber;
    private Boolean hasPendingDraft;
    private Long draftVersionId;
    @Builder.Default
    private List<PlanFeatureConfigurationItemDto> features = new ArrayList<>();
    private LocalDateTime updatedAt;
    private String updatedBy;
}

