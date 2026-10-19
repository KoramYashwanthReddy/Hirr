package com.hyrrapp.modules.billing.audit;

import com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationRequest;
import com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface AuditIntegrityService {

    void stampIntegrity(BillingAuditLogEntity entity);

    AuditIntegrityVerificationResultDto verifyIntegrity(AuditIntegrityVerificationRequest request, Authentication auth);

    AuditIntegrityVerificationResultDto verifyRecordIntegrity(String eventId);

    java.util.Optional<AuditIntegrityRunEntity> getVerificationRunByRunId(String runId);

    List<AuditIntegrityRunEntity> getRecentVerificationRuns();

    String computeRecordHash(BillingAuditLogEntity entity, String previousHash);
}
