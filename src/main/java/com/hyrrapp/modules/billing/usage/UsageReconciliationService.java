package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.modules.billing.usage.dto.UsageReconciliationLogDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface UsageReconciliationService {

    List<UsageReconciliationLogDto> inspectPeriodDiscrepancies(Long billingAccountId, String metricKey);

    UsageReconciliationLogDto resolveDiscrepancy(Long logId, String action, String actor);

    Page<UsageReconciliationLogDto> getReconciliationLogs(Long billingAccountId, Pageable pageable);

    Page<UsageReconciliationLogDto> getAllReconciliationLogs(Pageable pageable);
}
