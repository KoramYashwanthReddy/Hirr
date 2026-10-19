package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.modules.billing.usage.dto.OveragePolicyDto;
import com.hyrrapp.modules.billing.usage.dto.UsageOverageDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface OverageCalculationService {

    UsageOverageDto calculateOverage(UsagePeriodSummaryEntity closedSummary);

    UsageOverageDto approveOverage(Long overageId, String approvedBy);

    UsageOverageDto invoiceOverage(Long overageId, String actor);

    OveragePolicyDto getEffectivePolicy(Long billingAccountId, Long planId, String metricKey);

    OveragePolicyDto savePolicy(OveragePolicyDto policyDto);

    Page<UsageOverageDto> getOveragesForAccount(Long billingAccountId, Pageable pageable);

    Page<UsageOverageDto> getAllOverages(Pageable pageable);
}
