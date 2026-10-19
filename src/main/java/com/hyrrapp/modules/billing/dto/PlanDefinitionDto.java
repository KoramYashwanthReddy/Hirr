package com.hyrrapp.modules.billing.dto;

import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanDefinitionDto {
    private Long id;
    private String name;
    private String code;
    private String description;
    private PlanAudience audience;
    private PlanStatus status;
    private Integer displayOrder;
    private Integer currentVersionNumber;
    private Long activeVersionId;
    private BigDecimal currentPrice;
    private String currency;
    private BillingInterval billingInterval;
    private PlanVersionDto activeVersion;
    private List<PlanVersionDto> versions;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
