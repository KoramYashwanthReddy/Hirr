package com.hyrrapp.identity.service;

import com.hyrrapp.identity.entity.IdentityAuditEvent;
import com.hyrrapp.identity.repository.IdentityAuditEventRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@Slf4j
public class IdentityAuditRecorder {

    private final IdentityAuditEventRepository auditEventRepository;
    private final TransactionTemplate requiresNewTransaction;

    public IdentityAuditRecorder(IdentityAuditEventRepository auditEventRepository,
                                 PlatformTransactionManager transactionManager) {
        this.auditEventRepository = auditEventRepository;
        this.requiresNewTransaction = new TransactionTemplate(transactionManager);
        this.requiresNewTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void record(String eventType, String email, String outcome, String details, String ip) {
        IdentityAuditEvent event = IdentityAuditEvent.builder()
                .eventType(bounded(eventType, 50))
                .userEmail(bounded(email, 100))
                .outcome(bounded(outcome, 20))
                .details(bounded(details, 500))
                .ipAddress(bounded(ip, 45))
                .createdAt(Instant.now())
                .build();
        if ("SUCCESS".equalsIgnoreCase(outcome)
                && TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    try {
                        persistInNewTransaction(event);
                    } catch (RuntimeException failure) {
                        log.warn("Could not persist committed identity audit event {}; failureType={}",
                                eventType, failure.getClass().getSimpleName());
                    }
                }
            });
            return;
        }
        persistInNewTransaction(event);
    }

    private void persistInNewTransaction(IdentityAuditEvent event) {
        requiresNewTransaction.executeWithoutResult(status -> auditEventRepository.save(event));
    }

    private String bounded(String value, int maxLength) {
        if (value == null) return null;
        String safe = value.replaceAll("[\\p{Cntrl}]", " ").trim();
        return safe.length() <= maxLength ? safe : safe.substring(0, maxLength);
    }
}
