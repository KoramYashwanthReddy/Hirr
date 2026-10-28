package com.hyrrapp.modules.jobs.observability;

import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Enterprise Audit History Retention & Operational Cost Management (Module 35).
 * Enforces bounded, safe cleanup for operational diagnostic data while preserving
 * critical compliance, security, and tamper-evident audit records.
 */
@Service
@Slf4j
public class JobAuditRetentionService {

    private final SuperAdminAuditLogRepository auditLogRepository;

    @Value("${hyrrapp.audit.jobs.retention-days:365}")
    private int jobsAuditRetentionDays;

    @Value("${hyrrapp.audit.operational.retention-days:90}")
    private int operationalRetentionDays;

    @Autowired
    public JobAuditRetentionService(SuperAdminAuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Data
    @Builder
    public static class RetentionSummary {
        private long totalAuditRecords;
        private LocalDateTime oldestRecordTimestamp;
        private long operationalLogsBeyondRetention;
        private int configuredRetentionDays;
        private boolean autoPurgeEnabled;
    }

    @Transactional(readOnly = true)
    public RetentionSummary getRetentionSummary() {
        long total = auditLogRepository.count();
        LocalDateTime oldest = auditLogRepository.findAll().stream()
                .map(SuperAdminAuditLog::getTimestamp)
                .min(LocalDateTime::compareTo)
                .orElse(null);

        LocalDateTime cutoff = LocalDateTime.now().minusDays(operationalRetentionDays);
        long candidates = auditLogRepository.findAll().stream()
                .filter(l -> l.getTimestamp() != null && l.getTimestamp().isBefore(cutoff))
                .filter(l -> !isProtectedFromPurge(l))
                .count();

        return RetentionSummary.builder()
                .totalAuditRecords(total)
                .oldestRecordTimestamp(oldest)
                .operationalLogsBeyondRetention(candidates)
                .configuredRetentionDays(jobsAuditRetentionDays)
                .autoPurgeEnabled(false) // Safe by default: requires explicit invocation
                .build();
    }

    @Transactional
    public long purgeExpiredOperationalLogs(int daysToKeep, boolean dryRun) {
        int effectiveDays = Math.max(daysToKeep, 30); // Hard floor: Never purge logs newer than 30 days
        LocalDateTime cutoff = LocalDateTime.now().minusDays(effectiveDays);

        List<SuperAdminAuditLog> candidates = auditLogRepository.findAll().stream()
                .filter(l -> l.getTimestamp() != null && l.getTimestamp().isBefore(cutoff))
                .filter(l -> !isProtectedFromPurge(l))
                .limit(2000) // Bounded batch limit to avoid long transaction locks
                .toList();

        long eligibleCount = candidates.size();
        if (dryRun) {
            log.info("AUDIT RETENTION DRY-RUN | Evaluated cutoff: {} | Candidates: {}", cutoff, eligibleCount);
            return eligibleCount;
        }

        if (!candidates.isEmpty()) {
            auditLogRepository.deleteAllInBatch(candidates);
            log.info("AUDIT RETENTION PURGE | Successfully purged {} operational audit records older than {} days",
                    eligibleCount, effectiveDays);
        }

        return eligibleCount;
    }

    private boolean isProtectedFromPurge(SuperAdminAuditLog log) {
        if (log.getCategory() == null) return false;
        String cat = log.getCategory().toUpperCase();
        // NEVER purge security incidents, account security events, or compliance verification records
        return cat.equals(AuditCategory.SECURITY_INCIDENT.name()) ||
                cat.equals(AuditCategory.ACCOUNT_SECURITY.name()) ||
                cat.equals(AuditCategory.TENANT_GOVERNANCE.name()) ||
                cat.equals(AuditCategory.BILLING.name());
    }
}
