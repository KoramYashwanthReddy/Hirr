package com.hyrrapp.modules.company.service;

import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.modules.company.dto.VerificationAlertStatusDto;
import com.hyrrapp.modules.company.dto.VerificationOperationalHealthDto;
import com.hyrrapp.modules.company.entity.VerificationJobStatus;
import com.hyrrapp.modules.company.metrics.VerificationMetrics;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationSyncEventRepository;
import com.hyrrapp.modules.company.repository.VerificationBackgroundJobRepository;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Service managing operational health checks, telemetry snapshots,
 * and alerting thresholds for Company Verification (Module 29).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationOperationalHealthService {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final VerificationBackgroundJobRepository jobRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final CompanyVerificationSyncEventRepository syncEventRepository;
    private final RateLimitService rateLimitService;
    private final VerificationMetrics verificationMetrics;

    // Ephemeral 5-second cache to prevent DB overload from rapid dashboard polling
    private volatile CachedSnapshot cachedSnapshot;
    private static final long CACHE_TTL_MS = 5000;

    @Transactional(readOnly = true)
    public VerificationOperationalHealthDto getOperationalHealth() {
        long now = System.currentTimeMillis();
        CachedSnapshot current = cachedSnapshot;
        if (current != null && (now - current.timestampMs < CACHE_TTL_MS)) {
            return current.dto;
        }

        VerificationOperationalHealthDto fresh = computeOperationalHealth();
        cachedSnapshot = new CachedSnapshot(fresh, now);
        return fresh;
    }

    private VerificationOperationalHealthDto computeOperationalHealth() {
        // 1. Database check
        String dbStatus = "UP";
        try {
            jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        } catch (Exception ex) {
            log.warn("Operational health DB probe failed: {}", ex.getMessage());
            dbStatus = "DOWN";
        }

        // 2. Connection Pool statistics
        Map<String, Object> poolStats = getConnectionPoolStats();

        // 3. Background Job metrics
        Map<String, Object> jobStats = new LinkedHashMap<>();
        long queued = 0;
        long processing = 0;
        long retryWait = 0;
        long deadLetters = 0;
        Long oldestPendingSeconds = null;

        try {
            queued = jobRepository.countByStatus(VerificationJobStatus.QUEUED);
            processing = jobRepository.countByStatus(VerificationJobStatus.PROCESSING);
            retryWait = jobRepository.countByStatus(VerificationJobStatus.RETRY_WAIT);
            deadLetters = jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED);

            Optional<LocalDateTime> oldest = jobRepository.findOldestPendingScheduledAt();
            if (oldest.isPresent()) {
                oldestPendingSeconds = Math.max(0, Duration.between(oldest.get(), LocalDateTime.now()).getSeconds());
            }
        } catch (Exception ex) {
            log.warn("Operational health job repository query failed: {}", ex.getMessage());
        }

        String jobHealth = "HEALTHY";
        if (deadLetters > 50 || (oldestPendingSeconds != null && oldestPendingSeconds > 3600)) {
            jobHealth = "CRITICAL";
        } else if (deadLetters > 0 || (oldestPendingSeconds != null && oldestPendingSeconds > 900)) {
            jobHealth = "DEGRADED";
        }

        jobStats.put("queued", queued);
        jobStats.put("processing", processing);
        jobStats.put("retryWait", retryWait);
        jobStats.put("deadLetters", deadLetters);
        jobStats.put("oldestPendingSeconds", oldestPendingSeconds != null ? oldestPendingSeconds : 0);
        jobStats.put("healthStatus", jobHealth);

        // 4. Status Sync statistics
        Map<String, Object> syncStats = new LinkedHashMap<>();
        long syncCount = 0;
        try {
            syncCount = syncEventRepository.count();
        } catch (Exception ex) {
            log.warn("Operational health sync event query failed: {}", ex.getMessage());
        }
        syncStats.put("totalLedgerEvents", syncCount);
        syncStats.put("engineStatus", "OPERATIONAL");

        // 5. Rate Limiter state
        boolean rateLimitDegraded = rateLimitService.isDegraded();
        Map<String, Object> rateLimiterStats = Map.of(
                "status", rateLimitDegraded ? "DEGRADED_FALLBACK" : "OPERATIONAL",
                "mode", rateLimitDegraded ? "LOCAL_BOUNDED_FALLBACK" : "REDIS_DISTRIBUTED"
        );

        // 6. Resource utilization
        Runtime rt = Runtime.getRuntime();
        long heapUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long heapMaxMb = rt.maxMemory() / (1024 * 1024);
        int memPct = (heapMaxMb > 0) ? (int) Math.round(((double) heapUsedMb / heapMaxMb) * 100) : 0;

        Map<String, Object> resources = Map.of(
                "heapUsedMb", heapUsedMb,
                "heapMaxMb", heapMaxMb,
                "memoryUsagePct", memPct,
                "availableProcessors", rt.availableProcessors()
        );

        // Determine overall subsystem status
        String overallStatus = "HEALTHY";
        if ("DOWN".equals(dbStatus) || "CRITICAL".equals(jobHealth)) {
            overallStatus = "CRITICAL";
        } else if ("DEGRADED".equals(jobHealth) || rateLimitDegraded) {
            overallStatus = "DEGRADED";
        }

        return VerificationOperationalHealthDto.builder()
                .overallStatus(overallStatus)
                .databaseStatus(dbStatus)
                .connectionPool(poolStats)
                .backgroundJobs(jobStats)
                .statusSync(syncStats)
                .rateLimiter(rateLimiterStats)
                .resourceUtilization(resources)
                .timestamp(LocalDateTime.now())
                .build();
    }

    public Map<String, Object> getConnectionPoolStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        if (dataSource instanceof HikariDataSource hikari) {
            HikariPoolMXBean poolBean = hikari.getHikariPoolMXBean();
            if (poolBean != null) {
                stats.put("activeConnections", poolBean.getActiveConnections());
                stats.put("idleConnections", poolBean.getIdleConnections());
                stats.put("totalConnections", poolBean.getTotalConnections());
                stats.put("threadsAwaitingConnection", poolBean.getThreadsAwaitingConnection());
                stats.put("maxPoolSize", hikari.getMaximumPoolSize());
                stats.put("poolName", hikari.getPoolName());
                return stats;
            }
            stats.put("maxPoolSize", hikari.getMaximumPoolSize());
            stats.put("poolName", hikari.getPoolName());
            stats.put("status", "HIKARI_INITIALIZING");
            return stats;
        }

        stats.put("status", "STANDARD_DATASOURCE");
        stats.put("activeConnections", 1);
        stats.put("maxPoolSize", 20);
        return stats;
    }

    public Map<String, Object> getOperationalMetrics() {
        return verificationMetrics.getSnapshot();
    }

    @Transactional(readOnly = true)
    public VerificationAlertStatusDto evaluateAlertRules() {
        List<VerificationAlertStatusDto.AlertRuleEvaluation> evaluations = new ArrayList<>();
        int triggered = 0;

        // Rule 1: Verification Job Queue Backlog
        long queuedJobs = jobRepository.countByStatus(VerificationJobStatus.QUEUED);
        boolean queueBacklogTriggered = queuedJobs >= 500;
        if (queueBacklogTriggered) triggered++;
        evaluations.add(VerificationAlertStatusDto.AlertRuleEvaluation.builder()
                .ruleName("VERIFICATION_JOB_QUEUE_BACKLOG")
                .status(queueBacklogTriggered ? "TRIGGERED" : "OK")
                .severity("WARNING")
                .thresholdDescription("Queued jobs >= 500")
                .currentValue(queuedJobs)
                .recommendedResponse("Scale background job worker threads or verify poll interval")
                .build());

        // Rule 2: Oldest Pending Job Age
        Optional<LocalDateTime> oldest = jobRepository.findOldestPendingScheduledAt();
        long oldestSeconds = oldest.map(dt -> Math.max(0, Duration.between(dt, LocalDateTime.now()).getSeconds())).orElse(0L);
        boolean oldestAgeTriggered = oldestSeconds >= 900; // 15 min
        if (oldestAgeTriggered) triggered++;
        evaluations.add(VerificationAlertStatusDto.AlertRuleEvaluation.builder()
                .ruleName("VERIFICATION_JOB_OLDEST_PENDING")
                .status(oldestAgeTriggered ? "TRIGGERED" : "OK")
                .severity("CRITICAL")
                .thresholdDescription("Oldest pending job age >= 900s (15m)")
                .currentValue(oldestSeconds + "s")
                .recommendedResponse("Inspect stuck background workers, deadlocks, or expired leases")
                .build());

        // Rule 3: Dead-Letter Queue Growth
        long deadLetters = jobRepository.countByStatus(VerificationJobStatus.DEAD_LETTERED);
        boolean deadLettersTriggered = deadLetters >= 10;
        if (deadLettersTriggered) triggered++;
        evaluations.add(VerificationAlertStatusDto.AlertRuleEvaluation.builder()
                .ruleName("VERIFICATION_DEAD_LETTER_GROWTH")
                .status(deadLettersTriggered ? "TRIGGERED" : "OK")
                .severity("CRITICAL")
                .thresholdDescription("Dead-letter jobs >= 10")
                .currentValue(deadLetters)
                .recommendedResponse("Inspect failure categories and stack traces in dead-letter queue")
                .build());

        // Rule 4: Connection Pool Saturation
        Map<String, Object> pool = getConnectionPoolStats();
        int activeConn = (int) pool.getOrDefault("activeConnections", 0);
        int maxConn = (int) pool.getOrDefault("maxPoolSize", 20);
        double utilization = maxConn > 0 ? ((double) activeConn / maxConn) * 100 : 0;
        boolean poolTriggered = utilization >= 90.0;
        if (poolTriggered) triggered++;
        evaluations.add(VerificationAlertStatusDto.AlertRuleEvaluation.builder()
                .ruleName("DATABASE_POOL_SATURATION")
                .status(poolTriggered ? "TRIGGERED" : "OK")
                .severity("WARNING")
                .thresholdDescription("Connection pool utilization >= 90%")
                .currentValue(Math.round(utilization) + "% (" + activeConn + "/" + maxConn + ")")
                .recommendedResponse("Investigate connection leak, long transactions, or increase HikariCP maximumPoolSize")
                .build());

        // Rule 5: Rate Limiter Fallback State
        boolean rateLimitDegraded = rateLimitService.isDegraded();
        if (rateLimitDegraded) triggered++;
        evaluations.add(VerificationAlertStatusDto.AlertRuleEvaluation.builder()
                .ruleName("RATE_LIMITER_DEGRADED")
                .status(rateLimitDegraded ? "TRIGGERED" : "OK")
                .severity("WARNING")
                .thresholdDescription("Redis unavailable; local fallback rate limiter active")
                .currentValue(rateLimitDegraded ? "ACTIVE_FALLBACK" : "REDIS_OPERATIONAL")
                .recommendedResponse("Check Redis network connectivity and cluster health")
                .build());

        String systemStatus = (triggered == 0) ? "ALL_SYSTEMS_NORMAL" : (triggered > 2 ? "CRITICAL_ATTENTION_REQUIRED" : "WARNING_ACTIVE");

        return VerificationAlertStatusDto.builder()
                .systemStatus(systemStatus)
                .triggeredCount(triggered)
                .evaluations(evaluations)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    private static class CachedSnapshot {
        final VerificationOperationalHealthDto dto;
        final long timestampMs;

        CachedSnapshot(VerificationOperationalHealthDto dto, long timestampMs) {
            this.dto = dto;
            this.timestampMs = timestampMs;
        }
    }
}
