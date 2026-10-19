package com.hyrrapp.modules.company.event;

import com.hyrrapp.config.redis.CacheInvalidationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class CompanyVerificationSyncEventListener {

    private final CacheInvalidationService cacheInvalidationService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onVerificationStatusChanged(CompanyVerificationStatusChangedEvent event) {
        log.info("Company verification status changed post-commit: Company #{} (Case: {}) transitioned from {} to {} (Version: {})",
                event.getCompanyId(), event.getCaseNumber(), event.getFromStatus(), event.getToStatus(), event.getAggregateVersion());

        if (event.getCompanyId() != null) {
            cacheInvalidationService.invalidateCompanyVerification(event.getCompanyId());
            cacheInvalidationService.invalidateCompanyDashboard(event.getCompanyId());
        }
    }
}
