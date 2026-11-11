package com.hyrrapp.modules.referral.observability.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Operational and Financial Metrics Service for Referral & Hirr Credits Subsystems (Module 99).
 *
 * Exposes core financial signals via Micrometer to `/actuator/metrics` and Prometheus:
 * - hirr.credits.issuance.count (Counter)
 * - hirr.credits.consumption.count (Counter)
 * - hirr.referral.outbox.backlog (Gauge)
 * - hirr.credits.reconciliation.discrepancies (Gauge)
 * - hirr.credits.reconciliation.duration (Timer)
 */
@Service
@Slf4j
public class ReferralFinancialMetricsService {

    private final MeterRegistry meterRegistry;
    private final AtomicLong outboxBacklogGauge = new AtomicLong(0);
    private final AtomicLong openDiscrepanciesGauge = new AtomicLong(0);

    public ReferralFinancialMetricsService(ObjectProvider<MeterRegistry> meterRegistryProvider) {
        this.meterRegistry = meterRegistryProvider.getIfAvailable();
        if (this.meterRegistry != null) {
            Gauge.builder("hirr.referral.outbox.backlog", outboxBacklogGauge, AtomicLong::get)
                    .description("Current backlog count of unpublished referral and credit outbox events")
                    .register(this.meterRegistry);

            Gauge.builder("hirr.credits.reconciliation.discrepancies", openDiscrepanciesGauge, AtomicLong::get)
                    .description("Current count of unresolved financial discrepancies")
                    .register(this.meterRegistry);
            log.info("Referral & Hirr Credits Micrometer gauges initialized.");
        }
    }

    public void recordCreditIssuance(String type, BigDecimal amount) {
        if (meterRegistry != null && amount != null) {
            meterRegistry.counter("hirr.credits.issuance.count", "type", type != null ? type : "UNKNOWN")
                    .increment(amount.doubleValue());
        }
    }

    public void recordCreditConsumption(String type, BigDecimal amount) {
        if (meterRegistry != null && amount != null) {
            meterRegistry.counter("hirr.credits.consumption.count", "type", type != null ? type : "UNKNOWN")
                    .increment(amount.doubleValue());
        }
    }

    public void updateOutboxBacklog(long count) {
        outboxBacklogGauge.set(count);
    }

    public void updateOpenDiscrepancies(long count) {
        openDiscrepanciesGauge.set(count);
    }

    public void recordReconciliationDuration(long durationMs) {
        if (meterRegistry != null) {
            Timer.builder("hirr.credits.reconciliation.duration")
                    .description("Duration of cross-system financial reconciliation scan")
                    .register(meterRegistry)
                    .record(Duration.ofMillis(durationMs));
        }
    }

    public long getOutboxBacklog() {
        return outboxBacklogGauge.get();
    }

    public long getOpenDiscrepancies() {
        return openDiscrepanciesGauge.get();
    }

    public MeterRegistry getMeterRegistry() {
        return meterRegistry;
    }
}

