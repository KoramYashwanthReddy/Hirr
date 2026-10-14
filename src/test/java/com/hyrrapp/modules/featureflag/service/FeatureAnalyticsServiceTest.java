package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.dto.EvaluationOutcome;
import com.hyrrapp.modules.featureflag.dto.EvaluationReasonCode;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationDailyAggregate;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationEvent;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.impl.FeatureAnalyticsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureAnalyticsServiceTest {

    @Mock
    private FeatureEvaluationEventRepository eventRepository;

    @Mock
    private FeatureEvaluationDailyAggregateRepository aggregateRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private EnvironmentRepository environmentRepository;

    @Mock
    private FeatureFlagRolloutRepository rolloutRepository;

    @Mock
    private FeatureEvaluationMetrics metrics;

    @Mock
    private FeatureAnalyticsEventBuffer eventBuffer;

    @InjectMocks
    private FeatureAnalyticsServiceImpl analyticsService;

    private FeatureFlag testFlag;

    @BeforeEach
    void setUp() {
        testFlag = FeatureFlag.builder()
                .id(1L)
                .flagKey("CANDIDATE_MATCHING_V2")
                .name("Candidate Matching Engine V2")
                .status(FeatureFlagStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("getSummary returns correct metrics with non-zero events")
    void testGetSummary_NonZero() {
        Instant start = Instant.now().minus(7, ChronoUnit.DAYS);
        Instant end = Instant.now();

        when(eventRepository.countEvaluations(any(), any(), isNull(), isNull())).thenReturn(100L);
        when(eventRepository.countByOutcome(any(), any(), eq(EvaluationOutcome.ENABLED), isNull(), isNull())).thenReturn(70L);
        when(eventRepository.countByOutcome(any(), any(), eq(EvaluationOutcome.DISABLED), isNull(), isNull())).thenReturn(30L);
        when(eventRepository.getAverageLatency(any(), any(), isNull(), isNull())).thenReturn(12.5);

        FeatureEvaluationEvent sampleEv1 = FeatureEvaluationEvent.builder()
                .outcome(EvaluationOutcome.ENABLED)
                .reasonCode(EvaluationReasonCode.FEATURE_ENABLED)
                .latencyMs(10L)
                .build();
        FeatureEvaluationEvent sampleEv2 = FeatureEvaluationEvent.builder()
                .outcome(EvaluationOutcome.DISABLED)
                .reasonCode(EvaluationReasonCode.EVALUATION_ERROR)
                .latencyMs(15L)
                .build();

        when(eventRepository.findEventsFiltered(any(), any(), isNull(), isNull(), isNull(), any()))
                .thenReturn(Arrays.asList(sampleEv1, sampleEv2));

        FeatureAnalyticsSummaryResponse summary = analyticsService.getSummary(start, end, null, null);

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalEvaluations()).isEqualTo(100L);
        assertThat(summary.getEnabledEvaluations()).isEqualTo(70L);
        assertThat(summary.getDisabledEvaluations()).isEqualTo(30L);
        assertThat(summary.getErrorEvaluations()).isEqualTo(1L);
        assertThat(summary.getEnabledPercentage()).isEqualTo(70.0);
        assertThat(summary.getDisabledPercentage()).isEqualTo(30.0);
        assertThat(summary.getErrorPercentage()).isEqualTo(1.0);
        assertThat(summary.getAverageLatencyMs()).isEqualTo(12.5);
    }

    @Test
    @DisplayName("getSummary handles zero total evaluations without division by zero")
    void testGetSummary_ZeroTotal() {
        Instant start = Instant.now().minus(1, ChronoUnit.DAYS);
        Instant end = Instant.now();

        when(eventRepository.countEvaluations(any(), any(), isNull(), isNull())).thenReturn(0L);
        when(eventRepository.countByOutcome(any(), any(), eq(EvaluationOutcome.ENABLED), isNull(), isNull())).thenReturn(0L);
        when(eventRepository.countByOutcome(any(), any(), eq(EvaluationOutcome.DISABLED), isNull(), isNull())).thenReturn(0L);
        when(eventRepository.getAverageLatency(any(), any(), isNull(), isNull())).thenReturn(null);
        when(eventRepository.findEventsFiltered(any(), any(), isNull(), isNull(), isNull(), any()))
                .thenReturn(Collections.emptyList());

        FeatureAnalyticsSummaryResponse summary = analyticsService.getSummary(start, end, null, null);

        assertThat(summary.getTotalEvaluations()).isEqualTo(0L);
        assertThat(summary.getEnabledPercentage()).isEqualTo(0.0);
        assertThat(summary.getDisabledPercentage()).isEqualTo(0.0);
        assertThat(summary.getErrorPercentage()).isEqualTo(0.0);
        assertThat(summary.getAverageLatencyMs()).isEqualTo(0.0);
        assertThat(summary.getP95LatencyMs()).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Date range validation throws BadRequestException if start is after end")
    void testDateRangeValidation_StartAfterEnd() {
        Instant start = Instant.now();
        Instant end = start.minus(1, ChronoUnit.HOURS);

        assertThatThrownBy(() -> analyticsService.getSummary(start, end, null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Start time cannot be after end time");
    }

    @Test
    @DisplayName("Date range validation throws BadRequestException if range exceeds 90 days")
    void testDateRangeValidation_Exceeds90Days() {
        Instant start = Instant.now().minus(95, ChronoUnit.DAYS);
        Instant end = Instant.now();

        assertThatThrownBy(() -> analyticsService.getSummary(start, end, null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exceed 90 days");
    }

    @Test
    @DisplayName("getFeatureAnalytics throws ResourceNotFoundException if flag not found")
    void testGetFeatureAnalytics_NotFound() {
        when(featureFlagRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> analyticsService.getFeatureAnalytics(999L, null, null, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Feature flag not found");
    }

    @Test
    @DisplayName("getFeatureAnalytics returns breakdown by reason code")
    void testGetFeatureAnalytics_Success() {
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(testFlag));
        Instant start = Instant.now().minus(1, ChronoUnit.DAYS);
        Instant end = Instant.now();

        FeatureEvaluationEvent e1 = FeatureEvaluationEvent.builder()
                .outcome(EvaluationOutcome.ENABLED)
                .reasonCode(EvaluationReasonCode.FEATURE_ENABLED)
                .latencyMs(8L)
                .build();
        FeatureEvaluationEvent e2 = FeatureEvaluationEvent.builder()
                .outcome(EvaluationOutcome.DISABLED)
                .reasonCode(EvaluationReasonCode.ROLLOUT_NOT_ASSIGNED)
                .latencyMs(12L)
                .build();

        when(eventRepository.findEventsFiltered(any(), any(), eq("CANDIDATE_MATCHING_V2"), isNull(), isNull(), any()))
                .thenReturn(Arrays.asList(e1, e2));

        FeatureDetailAnalyticsResponse response = analyticsService.getFeatureAnalytics(1L, start, end, null);

        assertThat(response).isNotNull();
        assertThat(response.getFeatureKey()).isEqualTo("CANDIDATE_MATCHING_V2");
        assertThat(response.getTotalEvaluations()).isEqualTo(2L);
        assertThat(response.getEnabledEvaluations()).isEqualTo(1L);
        assertThat(response.getDisabledEvaluations()).isEqualTo(1L);
        assertThat(response.getReasonDistribution()).containsEntry("FEATURE_ENABLED", 1L);
        assertThat(response.getReasonDistribution()).containsEntry("ROLLOUT_NOT_ASSIGNED", 1L);
    }

    @Test
    @DisplayName("getTimeSeries generates hourly zero-filled points when range is <= 48h")
    void testGetTimeSeries_Hourly() {
        Instant start = Instant.now().minus(24, ChronoUnit.HOURS);
        Instant end = Instant.now();

        when(eventRepository.findEventsFiltered(any(), any(), isNull(), isNull(), isNull(), any()))
                .thenReturn(Collections.emptyList());

        List<EvaluationTimeSeriesPointResponse> series = analyticsService.getTimeSeries(start, end, "HOURLY", null, null, null);

        assertThat(series).isNotEmpty();
        assertThat(series.size()).isGreaterThanOrEqualTo(24);
        assertThat(series.get(0).getTotalEvaluations()).isEqualTo(0L);
    }

    @Test
    @DisplayName("getTopFeatures returns ranked list")
    void testGetTopFeatures() {
        Instant start = Instant.now().minus(7, ChronoUnit.DAYS);
        Instant end = Instant.now();

        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[]{"FLAG_A", 100L, 80L, 20L, 10.5});

        when(eventRepository.findTopFeatures(any(), any(), isNull(), isNull(), any())).thenReturn(rows);
        when(featureFlagRepository.findByFlagKey("FLAG_A")).thenReturn(Optional.of(testFlag));

        List<TopFeatureMetricResponse> top = analyticsService.getTopFeatures(start, end, null, null, 10);

        assertThat(top).hasSize(1);
        assertThat(top.get(0).getFeatureKey()).isEqualTo("FLAG_A");
        assertThat(top.get(0).getTotalEvaluations()).isEqualTo(100L);
        assertThat(top.get(0).getEnabledEvaluations()).isEqualTo(80L);
        assertThat(top.get(0).getEnabledPercentage()).isEqualTo(80.0);
    }

    @Test
    @DisplayName("getDependencyAnalytics aggregates dependency failure events correctly")
    void testGetDependencyAnalytics() {
        Instant start = Instant.now().minus(7, ChronoUnit.DAYS);
        Instant end = Instant.now();

        FeatureEvaluationEvent depEv = FeatureEvaluationEvent.builder()
                .featureKey("FLAG_A")
                .reasonCode(EvaluationReasonCode.DEPENDENCY_DISABLED)
                .reason("Requires FLAG_B")
                .build();

        when(eventRepository.findEventsFiltered(any(), any(), isNull(), isNull(), isNull(), any()))
                .thenReturn(Collections.singletonList(depEv));

        DependencyFailureAnalyticsResponse failures = analyticsService.getDependencyAnalytics(start, end, null);

        assertThat(failures).isNotNull();
        assertThat(failures.getTotalBlockedEvaluations()).isEqualTo(1);
        assertThat(failures.getReasonBreakdown()).containsEntry("DEPENDENCY_DISABLED", 1L);
    }

    @Test
    @DisplayName("getOperationalHealth aggregates health metrics")
    void testGetOperationalHealth() {
        when(eventBuffer.getQueueSize()).thenReturn(10);
        when(eventBuffer.getBufferCapacity()).thenReturn(10000);
        when(metrics.getTotalDroppedEvents()).thenReturn(0L);
        when(metrics.getTotalEvaluations()).thenReturn(500L);
        when(metrics.getTotalErrors()).thenReturn(2L);
        when(metrics.getAverageLatencyMs()).thenReturn(4.2);
        when(eventBuffer.getLastFlushTimestamp()).thenReturn(Instant.now());
        when(metrics.isMeterRegistryAvailable()).thenReturn(true);

        EvaluationOperationalHealthResponse health = analyticsService.getOperationalHealth();

        assertThat(health).isNotNull();
        assertThat(health.getStatus()).isEqualTo("HEALTHY");
        assertThat(health.getBufferQueueSize()).isEqualTo(10);
        assertThat(health.getTotalEvaluationsRecorded()).isEqualTo(500L);
        assertThat(health.getTotalErrorsRecorded()).isEqualTo(2L);
    }

    @Test
    @DisplayName("cleanupOldEvents deletes events older than retention days")
    void testCleanupOldEvents() {
        when(eventRepository.deleteEventsOlderThan(any(Instant.class))).thenReturn(42);

        int deleted = analyticsService.cleanupOldEvents(30);

        assertThat(deleted).isEqualTo(42);
        verify(eventRepository).deleteEventsOlderThan(any(Instant.class));
    }
}
