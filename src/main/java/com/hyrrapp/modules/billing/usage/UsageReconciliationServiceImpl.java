package com.hyrrapp.modules.billing.usage;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.billing.metering.UsageAggregationService;
import com.hyrrapp.modules.billing.usage.dto.UsageReconciliationLogDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class UsageReconciliationServiceImpl implements UsageReconciliationService {

    private final UsageReconciliationLogRepository reconciliationLogRepository;
    private final UsagePeriodSummaryRepository periodSummaryRepository;
    private final UsageAggregationService usageAggregationService;
    private final UsagePeriodSummaryService periodSummaryService;

    @Override
    @Transactional
    public List<UsageReconciliationLogDto> inspectPeriodDiscrepancies(Long billingAccountId, String metricKey) {
        String normKey = metricKey != null ? metricKey.trim().toLowerCase() : "";
        List<UsagePeriodSummaryEntity> closedPeriods = periodSummaryRepository
                .findLatestClosedPeriods(billingAccountId, normKey, PageRequest.of(0, 12));

        List<UsageReconciliationLogDto> detected = new ArrayList<>();

        for (UsagePeriodSummaryEntity period : closedPeriods) {
            BigDecimal liveUsage = usageAggregationService.getAggregateUsage(
                    billingAccountId, normKey, period.getPeriodStart(), period.getPeriodEnd()
            );

            BigDecimal recordedUsage = period.getNetUsageQuantity() != null
                    ? period.getNetUsageQuantity()
                    : BigDecimal.ZERO;

            if (liveUsage.compareTo(recordedUsage) != 0) {
                log.warn("Discrepancy detected for period summary id {}: live usage is {}, recorded was {}",
                        period.getId(), liveUsage, recordedUsage);

                UsageReconciliationLogEntity recLog = UsageReconciliationLogEntity.builder()
                        .billingAccountId(billingAccountId)
                        .metricKey(normKey)
                        .periodSummaryId(period.getId())
                        .discrepancyType(ReconciliationDiscrepancyType.USAGE_COUNT_MISMATCH)
                        .expectedQuantity(recordedUsage)
                        .actualQuantity(liveUsage)
                        .status("DETECTED")
                        .actionTaken("Discrepancy flagged during reconciliation inspection")
                        .build();

                UsageReconciliationLogEntity saved = reconciliationLogRepository.save(recLog);
                detected.add(toDto(saved));

                period.setStatus(PeriodSummaryStatus.RECONCILIATION_REQUIRED);
                periodSummaryRepository.save(period);
            }
        }

        return detected;
    }

    @Override
    @Transactional
    public UsageReconciliationLogDto resolveDiscrepancy(Long logId, String action, String actor) {
        UsageReconciliationLogEntity recLog = reconciliationLogRepository.findById(logId)
                .orElseThrow(() -> new ResourceNotFoundException("UsageReconciliationLog", "id", logId));

        if ("RESOLVED".equalsIgnoreCase(recLog.getStatus())) {
            return toDto(recLog);
        }

        if ("RECALCULATE".equalsIgnoreCase(action) && recLog.getPeriodSummaryId() != null) {
            periodSummaryService.recalculatePeriod(recLog.getPeriodSummaryId(), actor);
            recLog.setActionTaken("Period recalculated and synchronized with source usage records");
        } else {
            recLog.setActionTaken(action != null ? action : "Reviewed and resolved by administrator");
        }

        recLog.setStatus("RESOLVED");
        recLog.setResolvedBy(actor != null ? actor : "admin");
        recLog.setResolvedAt(LocalDateTime.now());

        UsageReconciliationLogEntity saved = reconciliationLogRepository.save(recLog);
        log.info("Resolved usage reconciliation log id: {} with action: {}", logId, action);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsageReconciliationLogDto> getReconciliationLogs(Long billingAccountId, Pageable pageable) {
        return reconciliationLogRepository.findByBillingAccountId(billingAccountId, pageable).map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<UsageReconciliationLogDto> getAllReconciliationLogs(Pageable pageable) {
        return reconciliationLogRepository.findAll(pageable).map(this::toDto);
    }

    private UsageReconciliationLogDto toDto(UsageReconciliationLogEntity e) {
        return UsageReconciliationLogDto.builder()
                .id(e.getId())
                .billingAccountId(e.getBillingAccountId())
                .metricKey(e.getMetricKey())
                .periodSummaryId(e.getPeriodSummaryId())
                .discrepancyType(e.getDiscrepancyType())
                .expectedQuantity(e.getExpectedQuantity())
                .actualQuantity(e.getActualQuantity())
                .status(e.getStatus())
                .actionTaken(e.getActionTaken())
                .resolvedBy(e.getResolvedBy())
                .resolvedAt(e.getResolvedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
