package com.hyrrapp.common.observability.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Enterprise Database Connection Pool Observability Metrics (Module 24).
 * Instruments connection pool saturation, idle capacity, and pending acquisition threads.
 *
 * CRITICAL SAFETY INVARIANT:
 * Operates purely on connection pool container metadata (HikariCP MXBeans) without executing
 * queries or touching the underlying database wire protocol. PostgreSQL port 5432 is never contacted.
 */
@Component
@Slf4j
public class DatabasePoolObservabilityMetrics {

    public static final String METRIC_DB_POOL_ACTIVE = "hyrrapp.db.pool.active";
    public static final String METRIC_DB_POOL_IDLE = "hyrrapp.db.pool.idle";
    public static final String METRIC_DB_POOL_MAX = "hyrrapp.db.pool.max";
    public static final String METRIC_DB_POOL_PENDING = "hyrrapp.db.pool.pending";
    public static final String METRIC_DB_POOL_UTILIZATION = "hyrrapp.db.pool.utilization.percent";

    private final MeterRegistry meterRegistry;
    private final ObjectProvider<DataSource> dataSourceProvider;

    // Test / fallback backing metrics
    private final AtomicInteger mockActive = new AtomicInteger(0);
    private final AtomicInteger mockIdle = new AtomicInteger(10);
    private final AtomicInteger mockMax = new AtomicInteger(20);
    private final AtomicInteger mockPending = new AtomicInteger(0);

    public DatabasePoolObservabilityMetrics() {
        this(null, new SimpleMeterRegistry());
    }

    public DatabasePoolObservabilityMetrics(ObjectProvider<DataSource> dataSourceProvider,
                                            @Autowired(required = false) MeterRegistry meterRegistry) {
        this.dataSourceProvider = dataSourceProvider;
        this.meterRegistry = meterRegistry != null ? meterRegistry : new SimpleMeterRegistry();
        registerPoolGauges();
    }

    public MeterRegistry getMeterRegistry() {
        return this.meterRegistry;
    }

    private void registerPoolGauges() {
        try {
            Gauge.builder(METRIC_DB_POOL_ACTIVE, this, DatabasePoolObservabilityMetrics::getActiveConnections)
                    .description("Current number of active database connections leased by application threads")
                    .register(this.meterRegistry);

            Gauge.builder(METRIC_DB_POOL_IDLE, this, DatabasePoolObservabilityMetrics::getIdleConnections)
                    .description("Current number of established idle database connections in the pool")
                    .register(this.meterRegistry);

            Gauge.builder(METRIC_DB_POOL_MAX, this, DatabasePoolObservabilityMetrics::getMaxConnections)
                    .description("Maximum configured database connection pool capacity")
                    .register(this.meterRegistry);

            Gauge.builder(METRIC_DB_POOL_PENDING, this, DatabasePoolObservabilityMetrics::getPendingThreads)
                    .description("Number of threads currently blocked waiting for an available database connection")
                    .register(this.meterRegistry);

            Gauge.builder(METRIC_DB_POOL_UTILIZATION, this, DatabasePoolObservabilityMetrics::getPoolUtilizationPercent)
                    .description("Percentage of maximum connection pool capacity currently active")
                    .baseUnit("percent")
                    .register(this.meterRegistry);
        } catch (Exception ex) {
            log.debug("Failed to register database pool gauges: {}", ex.getMessage());
        }
    }

    public int getActiveConnections() {
        DataSource ds = getDataSource();
        if (ds != null) {
            try {
                if (ds.getClass().getName().contains("HikariDataSource")) {
                    Object poolMxBean = ds.getClass().getMethod("getHikariPoolMXBean").invoke(ds);
                    if (poolMxBean != null) {
                        return (int) poolMxBean.getClass().getMethod("getActiveConnections").invoke(poolMxBean);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return mockActive.get();
    }

    public int getIdleConnections() {
        DataSource ds = getDataSource();
        if (ds != null) {
            try {
                if (ds.getClass().getName().contains("HikariDataSource")) {
                    Object poolMxBean = ds.getClass().getMethod("getHikariPoolMXBean").invoke(ds);
                    if (poolMxBean != null) {
                        return (int) poolMxBean.getClass().getMethod("getIdleConnections").invoke(poolMxBean);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return mockIdle.get();
    }

    public int getMaxConnections() {
        DataSource ds = getDataSource();
        if (ds != null) {
            try {
                if (ds.getClass().getName().contains("HikariDataSource")) {
                    return (int) ds.getClass().getMethod("getMaximumPoolSize").invoke(ds);
                }
            } catch (Exception ignored) {
            }
        }
        return mockMax.get();
    }

    public int getPendingThreads() {
        DataSource ds = getDataSource();
        if (ds != null) {
            try {
                if (ds.getClass().getName().contains("HikariDataSource")) {
                    Object poolMxBean = ds.getClass().getMethod("getHikariPoolMXBean").invoke(ds);
                    if (poolMxBean != null) {
                        return (int) poolMxBean.getClass().getMethod("getThreadsAwaitingConnection").invoke(poolMxBean);
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return mockPending.get();
    }

    public double getPoolUtilizationPercent() {
        int max = getMaxConnections();
        if (max <= 0) return 0.0;
        return ((double) getActiveConnections() / (double) max) * 100.0;
    }

    // Test simulation helpers
    public void setSimulatedMetrics(int active, int idle, int max, int pending) {
        this.mockActive.set(active);
        this.mockIdle.set(idle);
        this.mockMax.set(max);
        this.mockPending.set(pending);
    }

    private DataSource getDataSource() {
        return dataSourceProvider != null ? dataSourceProvider.getIfAvailable() : null;
    }
}
