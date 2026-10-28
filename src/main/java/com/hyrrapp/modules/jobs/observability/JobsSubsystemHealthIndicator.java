package com.hyrrapp.modules.jobs.observability;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Enterprise Jobs Subsystem Health Contributor (Module 35).
 * Reports operational readiness of the Jobs domain, database tables,
 * audit log persistence, lifecycle schedulers, and cache resilience.
 */
@Component("jobsSubsystem")
@Slf4j
public class JobsSubsystemHealthIndicator implements HealthIndicator {

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<JobPostingRepository> jobPostingRepositoryProvider;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;
    private final ObjectProvider<CacheService> cacheServiceProvider;

    @Value("${app.redis.enabled:false}")
    private boolean redisEnabled;

    private static final AtomicReference<LocalDateTime> lastSchedulerHeartbeat = new AtomicReference<>(LocalDateTime.now());
    private static final AtomicLong schedulerFailureCount = new AtomicLong(0);

    @Autowired
    public JobsSubsystemHealthIndicator(
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<JobPostingRepository> jobPostingRepositoryProvider,
            ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider,
            ObjectProvider<CacheService> cacheServiceProvider) {
        this.dataSourceProvider = dataSourceProvider;
        this.jobPostingRepositoryProvider = jobPostingRepositoryProvider;
        this.auditLogRepositoryProvider = auditLogRepositoryProvider;
        this.cacheServiceProvider = cacheServiceProvider;
    }

    public static void recordSchedulerSuccess() {
        lastSchedulerHeartbeat.set(LocalDateTime.now());
        schedulerFailureCount.set(0);
    }

    public static void recordSchedulerFailure() {
        schedulerFailureCount.incrementAndGet();
    }

    @Override
    public Health health() {
        Map<String, Object> details = new HashMap<>();

        // 1. Database Health for Jobs
        boolean dbHealthy = checkDatabaseConnectivity();
        details.put("databaseConnectivity", dbHealthy ? "UP" : "DOWN");

        // 2. Audit Trail Subsystem
        boolean auditHealthy = checkAuditSubsystem();
        details.put("auditSubsystem", auditHealthy ? "HEALTHY" : "DEGRADED");

        // 3. Jobs Cache Subsystem (Module 32 Resilient Fallback)
        String cacheState = checkCacheResilience();
        details.put("cacheStatus", cacheState);

        // 4. Background Lifecycle Scheduler Health
        LocalDateTime lastHeartbeat = lastSchedulerHeartbeat.get();
        long failures = schedulerFailureCount.get();
        details.put("schedulerStatus", failures == 0 ? "HEALTHY" : (failures < 3 ? "WARNING" : "DEGRADED"));
        details.put("lastSchedulerHeartbeat", lastHeartbeat != null ? lastHeartbeat.toString() : "NEVER");
        details.put("consecutiveSchedulerFailures", failures);

        if (!dbHealthy) {
            return Health.down().withDetails(details).build();
        }

        return Health.up().withDetails(details).build();
    }

    private boolean checkDatabaseConnectivity() {
        DataSource ds = dataSourceProvider.getIfAvailable();
        if (ds == null) return false;
        try (Connection conn = ds.getConnection()) {
            return conn.isValid(2);
        } catch (Exception ex) {
            log.warn("Jobs health indicator: Database connection check failed: {}", ex.getMessage());
            return false;
        }
    }

    private boolean checkAuditSubsystem() {
        SuperAdminAuditLogRepository repo = auditLogRepositoryProvider.getIfAvailable();
        if (repo == null) return false;
        try {
            return repo.count() >= 0;
        } catch (Exception ex) {
            log.warn("Jobs health indicator: Audit repository check failed: {}", ex.getMessage());
            return false;
        }
    }

    private String checkCacheResilience() {
        CacheService cache = cacheServiceProvider.getIfAvailable();
        if (!redisEnabled || cache == null) {
            return "IN_MEMORY_FALLBACK";
        }
        try {
            boolean available = cache.isAvailable();
            return available ? "REDIS_CONNECTED" : "IN_MEMORY_FALLBACK";
        } catch (Exception ex) {
            return "IN_MEMORY_FALLBACK";
        }
    }
}
