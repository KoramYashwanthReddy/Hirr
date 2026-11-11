package com.hyrrapp.modules.billing.entitlement;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class EntitlementEvaluationAuditWriter {

    private final EntitlementEvaluationAuditRepository auditRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(EntitlementEvaluationAuditEntity audit) {
        if (auditRepository != null) {
            auditRepository.save(audit);
        }
    }
}

