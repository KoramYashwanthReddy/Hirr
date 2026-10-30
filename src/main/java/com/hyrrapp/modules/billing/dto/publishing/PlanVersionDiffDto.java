package com.hyrrapp.modules.billing.dto.publishing;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanVersionDiffDto {
    private Long planId;
    private String planCode;
    private Long draftVersionId;
    private Integer draftVersionNumber;
    private Long publishedVersionId;
    private Integer publishedVersionNumber;
    private boolean hasPublishedVersion;

    private boolean priceChanged;
    private BigDecimal currentPrice;
    private BigDecimal proposedPrice;

    private boolean currencyChanged;
    private String currentCurrency;
    private String proposedCurrency;

    private boolean intervalChanged;
    private BillingInterval currentInterval;
    private BillingInterval proposedInterval;

    private boolean trialChanged;
    private Integer currentTrialDays;
    private Integer proposedTrialDays;

    @Builder.Default
    private List<String> addedFeatures = new ArrayList<>();

    @Builder.Default
    private List<String> removedFeatures = new ArrayList<>();

    @Builder.Default
    private Map<String, String> modifiedLimits = new HashMap<>();

    private long affectedSubscribersCount;
    private boolean approvalRequired;
    private boolean hasSensitiveDowngrades;

    private String financialImpactSummary;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}
