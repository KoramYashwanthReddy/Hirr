package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.modules.billing.usage.dto.CustomerUsagePeriodHistoryDto;
import com.hyrrapp.modules.billing.usage.dto.PeriodCloseRequest;
import com.hyrrapp.modules.billing.usage.dto.PeriodRecalculationPreviewDto;
import com.hyrrapp.modules.billing.usage.dto.UsagePeriodSummaryDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface UsagePeriodSummaryService {

    UsagePeriodSummaryDto getOrCreateCurrentPeriodSummary(Long billingAccountId, String metricKey);

    UsagePeriodSummaryDto closePeriod(PeriodCloseRequest request, String actor);

    UsagePeriodSummaryDto recalculatePeriod(Long periodSummaryId, String actor);

    PeriodRecalculationPreviewDto previewRecalculation(Long periodSummaryId);

    UsagePeriodSummaryDto getPeriodSummary(Long periodSummaryId);

    Page<UsagePeriodSummaryDto> getPeriodsForAccount(Long billingAccountId, Pageable pageable);

    List<UsagePeriodSummaryDto> getOpenPeriodsForAccount(Long billingAccountId);

    CustomerUsagePeriodHistoryDto getCustomerUsageHistory(Long billingAccountId, Long companyId, Authentication auth);

    void notifyLateArrivingUsage(Long billingAccountId, String metricKey, LocalDateTime eventTimestamp, BigDecimal quantity);
}
