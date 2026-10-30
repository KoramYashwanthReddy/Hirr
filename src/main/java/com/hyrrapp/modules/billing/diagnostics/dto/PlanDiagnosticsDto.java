package com.hyrrapp.modules.billing.diagnostics.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import com.hyrrapp.modules.billing.entity.PlanVersionStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanDiagnosticsDto {

    private Long planId;
    private String planCode;
    private String planName;
    private PlanAudience audience;
    private PlanStatus status;
    private BigDecimal price;
    private String currency;
    private BillingInterval billingInterval;

    // Effective Version Info
    private Long activeVersionId;
    private Integer currentVersionNumber;
    private PlanVersionStatus activeVersionStatus;
    private LocalDateTime publishedAt;
    private String publishedBy;

    private boolean hasPendingApprovalDraft;
    private Long pendingDraftVersionId;

    // Entitlement & Quota Details
    @Builder.Default
    private List<String> enabledFeatureKeys = new ArrayList<>();

    @Builder.Default
    private Map<String, Long> numericLimits = new HashMap<>();

    @Builder.Default
    private Map<String, Boolean> unlimitedFlags = new HashMap<>();

    private long activeSubscribersCount;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

