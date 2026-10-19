package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.security.BillingOwnershipGuard;
import com.hyrrapp.modules.billing.usage.OverageCalculationService;
import com.hyrrapp.modules.billing.usage.UsagePeriodSummaryService;
import com.hyrrapp.modules.billing.usage.UsageRolloverService;
import com.hyrrapp.modules.billing.usage.dto.CustomerUsagePeriodHistoryDto;
import com.hyrrapp.modules.billing.usage.dto.UsageOverageDto;
import com.hyrrapp.modules.billing.usage.dto.UsagePeriodSummaryDto;
import com.hyrrapp.modules.billing.usage.dto.UsageRolloverDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/billing/usage")
@RequiredArgsConstructor
@Slf4j
public class CustomerUsagePeriodController {

    private final UsagePeriodSummaryService periodSummaryService;
    private final UsageRolloverService rolloverService;
    private final OverageCalculationService overageCalculationService;
    private final BillingAccountRepository billingAccountRepository;
    private final BillingOwnershipGuard billingOwnershipGuard;

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CustomerUsagePeriodHistoryDto> getUsageSummary(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Authentication auth
    ) {
        Long resolvedAccId = resolveAndAuthorize(billingAccountId, companyId, auth);
        CustomerUsagePeriodHistoryDto history = periodSummaryService.getCustomerUsageHistory(resolvedAccId, companyId, auth);
        return ResponseEntity.ok(history);
    }

    @GetMapping("/periods")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Page<UsagePeriodSummaryDto>> getPeriods(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Pageable pageable,
            Authentication auth
    ) {
        Long resolvedAccId = resolveAndAuthorize(billingAccountId, companyId, auth);
        return ResponseEntity.ok(periodSummaryService.getPeriodsForAccount(resolvedAccId, pageable));
    }

    @GetMapping("/periods/{periodId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UsagePeriodSummaryDto> getPeriodDetails(
            @PathVariable Long periodId,
            Authentication auth
    ) {
        UsagePeriodSummaryDto summary = periodSummaryService.getPeriodSummary(periodId);
        billingOwnershipGuard.assertCanAccessBillingAccount(auth, summary.getBillingAccountId());
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/overages")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Page<UsageOverageDto>> getOverages(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Pageable pageable,
            Authentication auth
    ) {
        Long resolvedAccId = resolveAndAuthorize(billingAccountId, companyId, auth);
        return ResponseEntity.ok(overageCalculationService.getOveragesForAccount(resolvedAccId, pageable));
    }

    @GetMapping("/rollover")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<UsageRolloverDto>> getRolloverBalances(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Authentication auth
    ) {
        Long resolvedAccId = resolveAndAuthorize(billingAccountId, companyId, auth);
        return ResponseEntity.ok(rolloverService.getActiveRolloversForAccount(resolvedAccId));
    }

    @GetMapping("/period-history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Page<UsagePeriodSummaryDto>> getHistory(
            @RequestParam(required = false) Long billingAccountId,
            @RequestParam(required = false) Long companyId,
            Pageable pageable,
            Authentication auth
    ) {
        Long resolvedAccId = resolveAndAuthorize(billingAccountId, companyId, auth);
        return ResponseEntity.ok(periodSummaryService.getPeriodsForAccount(resolvedAccId, pageable));
    }

    private Long resolveAndAuthorize(Long billingAccountId, Long companyId, Authentication auth) {
        if (billingAccountId != null) {
            billingOwnershipGuard.assertCanAccessBillingAccount(auth, billingAccountId);
            return billingAccountId;
        }
        if (companyId != null) {
            billingOwnershipGuard.assertCompanyAccess(auth, companyId);
            return billingAccountRepository.findByCompanyId(companyId)
                    .map(BillingAccountEntity::getId)
                    .orElseThrow(() -> new IllegalArgumentException("No billing account associated with company " + companyId));
        }
        throw new IllegalArgumentException("Either billingAccountId or companyId must be provided");
    }
}
