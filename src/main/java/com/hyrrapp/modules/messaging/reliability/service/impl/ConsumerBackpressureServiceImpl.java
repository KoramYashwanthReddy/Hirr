package com.hyrrapp.modules.messaging.reliability.service.impl;

import com.hyrrapp.modules.messaging.reliability.dto.BackpressureStatusDto;
import com.hyrrapp.modules.messaging.reliability.service.ConsumerBackpressureService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@Slf4j
public class ConsumerBackpressureServiceImpl implements ConsumerBackpressureService {

    private final ObjectProvider<DataSource> dataSourceProvider;
    private final ObjectProvider<StringRedisTemplate> redisTemplateProvider;
    private final SuperAdminAuditLogService auditLogService;

    private final Set<String> pausedConsumers = ConcurrentHashMap.newKeySet();
    private final Map<String, AtomicInteger> consumerInFlightMap = new ConcurrentHashMap<>();
    private final AtomicInteger globalInFlightCount = new AtomicInteger(0);

    private volatile int maxConcurrencyLimit = 200;
    private static final double THROTTLE_THRESHOLD_RATIO = 0.85;

    public ConsumerBackpressureServiceImpl(
            ObjectProvider<DataSource> dataSourceProvider,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            SuperAdminAuditLogService auditLogService) {
        this.dataSourceProvider = dataSourceProvider;
        this.redisTemplateProvider = redisTemplateProvider;
        this.auditLogService = auditLogService;
    }

    @Override
    public BackpressureStatusDto getBackpressureStatus() {
        int activeInFlight = globalInFlightCount.get();
        double loadFactor = maxConcurrencyLimit > 0 ? (double) activeInFlight / maxConcurrencyLimit : 0.0;
        boolean throttled = loadFactor >= THROTTLE_THRESHOLD_RATIO;

        boolean dbHealthy = checkDatabaseHealth();
        boolean redisHealthy = checkRedisHealth();

        Map<String, Integer> counts = new HashMap<>();
        consumerInFlightMap.forEach((k, v) -> counts.put(k, v.get()));

        return BackpressureStatusDto.builder()
                .systemThrottled(throttled || !dbHealthy)
                .activeInFlightMessages(activeInFlight)
                .maxConcurrencyLimit(maxConcurrencyLimit)
                .currentLoadFactor(Math.round(loadFactor * 100.0) / 100.0)
                .databaseHealthy(dbHealthy)
                .redisHealthy(redisHealthy)
                .pausedConsumers(new HashSet<>(pausedConsumers))
                .consumerInFlightCounts(counts)
                .build();
    }

    @Override
    public void pauseConsumer(String consumerGroup, String reason, String actorEmail) {
        if (consumerGroup == null || consumerGroup.trim().isBlank()) {
            throw new IllegalArgumentException("consumerGroup cannot be blank");
        }
        String normalized = consumerGroup.trim().toLowerCase();
        pausedConsumers.add(normalized);
        log.warn("Consumer group [{}] has been PAUSED by [{}]. Reason: {}", normalized, actorEmail, reason);

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "CONSUMER_PAUSED",
                String.format("Paused consumer group [%s]. Reason: %s", normalized, reason),
                "MESSAGING_BACKPRESSURE",
                AuditSeverity.HIGH,
                "SUCCESS",
                null,
                String.format("{\"consumerGroup\":\"%s\"}", normalized)
        );
    }

    @Override
    public void resumeConsumer(String consumerGroup, String actorEmail) {
        if (consumerGroup == null || consumerGroup.trim().isBlank()) {
            throw new IllegalArgumentException("consumerGroup cannot be blank");
        }
        String normalized = consumerGroup.trim().toLowerCase();
        boolean removed = pausedConsumers.remove(normalized);
        log.info("Consumer group [{}] RESUMED by [{}]. Was paused: {}", normalized, actorEmail, removed);

        auditLogService.logAction(
                null,
                actorEmail,
                null,
                null,
                "CONSUMER_RESUMED",
                String.format("Resumed consumer group [%s]", normalized),
                "MESSAGING_BACKPRESSURE",
                AuditSeverity.MEDIUM,
                "SUCCESS",
                null,
                String.format("{\"consumerGroup\":\"%s\"}", normalized)
        );
    }

    @Override
    public boolean isConsumerPaused(String consumerGroup) {
        if (consumerGroup == null) return false;
        return pausedConsumers.contains(consumerGroup.trim().toLowerCase());
    }

    @Override
    public void recordMessageInFlight(String consumerGroup) {
        if (consumerGroup != null) {
            consumerInFlightMap.computeIfAbsent(consumerGroup.trim().toLowerCase(), k -> new AtomicInteger(0))
                    .incrementAndGet();
        }
        globalInFlightCount.incrementAndGet();
    }

    @Override
    public void releaseMessageInFlight(String consumerGroup) {
        if (consumerGroup != null) {
            AtomicInteger counter = consumerInFlightMap.get(consumerGroup.trim().toLowerCase());
            if (counter != null && counter.get() > 0) {
                counter.decrementAndGet();
            }
        }
        if (globalInFlightCount.get() > 0) {
            globalInFlightCount.decrementAndGet();
        }
    }

    @Override
    public boolean shouldApplyBackpressure(String consumerGroup) {
        if (isConsumerPaused(consumerGroup)) {
            return true;
        }

        int inFlight = globalInFlightCount.get();
        if (inFlight >= maxConcurrencyLimit) {
            return true;
        }

        if (consumerGroup != null) {
            AtomicInteger groupCount = consumerInFlightMap.get(consumerGroup.trim().toLowerCase());
            // Individual consumer throttling threshold at 50% max limit
            if (groupCount != null && groupCount.get() >= (maxConcurrencyLimit / 2)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public void setMaxConcurrencyLimit(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Max concurrency limit must be at least 1");
        }
        this.maxConcurrencyLimit = limit;
        log.info("Updated messaging maxConcurrencyLimit to {}", limit);
    }

    private boolean checkDatabaseHealth() {
        DataSource ds = dataSourceProvider.getIfAvailable();
        if (ds == null) {
            return true;
        }
        try (Connection conn = ds.getConnection()) {
            return conn.isValid(2);
        } catch (Exception ex) {
            log.warn("Database health check probe failed: {}", ex.getMessage());
            return false;
        }
    }

    private boolean checkRedisHealth() {
        StringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
        if (redis == null) {
            return true;
        }
        try {
            String ping = redis.getConnectionFactory().getConnection().ping();
            return "PONG".equalsIgnoreCase(ping);
        } catch (Exception ex) {
            log.warn("Redis health check probe failed: {}", ex.getMessage());
            return false;
        }
    }
}

