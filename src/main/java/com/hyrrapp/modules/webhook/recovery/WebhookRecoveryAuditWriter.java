package com.hyrrapp.modules.webhook.recovery;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WebhookRecoveryAuditWriter {
    private final WebhookRecoveryAuditRepository repository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(WebhookRecoveryAudit audit) {
        repository.save(audit);
    }
}
