package com.hyrrapp.modules.featureflag.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.featureflag.dto.UpdateFeatureEnvironmentConfigRequest;
import com.hyrrapp.modules.featureflag.dto.UpdateRolloutRequest;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.impl.FeatureScheduleExecutionEngineImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureScheduleExecutionEngineTest {

    @Mock
    private FeatureFlagScheduleRepository scheduleRepository;

    @Mock
    private FeatureFlagScheduleHistoryRepository historyRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private EnvironmentRepository environmentRepository;

    @Mock
    private FeatureFlagRolloutRepository rolloutRepository;

    @Mock
    private FeatureFlagService featureFlagService;

    @Mock
    private EnvironmentService environmentService;

    @Mock
    private RolloutService rolloutService;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private ObjectMapper objectMapper;
    private FeatureScheduleExecutionEngineImpl engine;
    private Clock fixedClock;

    private FeatureFlag testFlag;
    private Environment testEnv;
    private FeatureFlagRollout testRollout;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        fixedClock = Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneOffset.UTC);

        engine = new FeatureScheduleExecutionEngineImpl(
                scheduleRepository,
                historyRepository,
                featureFlagRepository,
                environmentRepository,
                rolloutRepository,
                featureFlagService,
                environmentService,
                rolloutService,
                auditLogService,
                objectMapper
        );
        engine.setClock(fixedClock);

        testFlag = FeatureFlag.builder()
                .id(1L)
                .name("AI Smart Matcher")
                .flagKey("AI_SMART_MATCHER")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        testEnv = Environment.builder()
                .id(2L)
                .name("Staging")
                .key("staging")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        testRollout = FeatureFlagRollout.builder()
                .id(3L)
                .name("Gradual Matcher")
                .featureFlag(testFlag)
                .environment(testEnv)
                .rolloutPercentage(20)
                .rolloutUnit(RolloutUnit.USER)
                .status(RolloutStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Execution - Concurrency: Atomic claim prevents multiple instances executing the same schedule")
    void testConcurrencyAtomicClaim() {
        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(10L)
                .name("Due Activation")
                .operationType(ScheduleOperationType.FEATURE_ACTIVATE)
                .featureFlag(testFlag)
                .environment(testEnv)
                .status(ScheduleStatus.SCHEDULED)
                .scheduledTime(Instant.parse("2026-10-15T11:55:00Z"))
                .build();

        when(scheduleRepository.findDueSchedules(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(schedule));

        // Instance A successfully claims schedule 10 (returns 1)
        when(scheduleRepository.claimScheduleForExecution(eq(10L), eq(ScheduleStatus.EXECUTING), any(Instant.class)))
                .thenReturn(1);

        when(scheduleRepository.findById(10L)).thenReturn(Optional.of(schedule));

        int processed = engine.processDueSchedules();
        assertThat(processed).isEqualTo(1);
        verify(environmentService).updateFeatureEnvironmentConfig(eq(2L), eq(1L), any(UpdateFeatureEnvironmentConfigRequest.class), any(), any());
    }

    @Test
    @DisplayName("Execution - Concurrency: If another worker already claimed schedule, current worker skips it safely")
    void testConcurrencyClaimSkippedWhenAlreadyClaimed() {
        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(10L)
                .name("Due Activation")
                .operationType(ScheduleOperationType.FEATURE_ACTIVATE)
                .status(ScheduleStatus.SCHEDULED)
                .scheduledTime(Instant.parse("2026-10-15T11:55:00Z"))
                .build();

        when(scheduleRepository.findDueSchedules(any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(schedule));

        // Claim returns 0 because another worker concurrently claimed it
        when(scheduleRepository.claimScheduleForExecution(eq(10L), eq(ScheduleStatus.EXECUTING), any(Instant.class)))
                .thenReturn(0);

        int processed = engine.processDueSchedules();
        assertThat(processed).isEqualTo(0);
        verify(environmentService, never()).updateFeatureEnvironmentConfig(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Execution - Successfully executes ROLLOUT_PERCENTAGE_UPDATE operation")
    void testExecuteRolloutPercentageUpdate() {
        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(20L)
                .name("Scale to 50%")
                .operationType(ScheduleOperationType.ROLLOUT_PERCENTAGE_UPDATE)
                .featureFlag(testFlag)
                .environment(testEnv)
                .rollout(testRollout)
                .payloadJson("{\"rolloutPercentage\": 50}")
                .status(ScheduleStatus.EXECUTING)
                .attemptCount(1)
                .maxRetries(3)
                .build();

        when(scheduleRepository.findById(20L)).thenReturn(Optional.of(schedule));

        boolean success = engine.executeSchedule(20L, false, "SYSTEM_SCHEDULER");

        assertThat(success).isTrue();
        assertThat(schedule.getStatus()).isEqualTo(ScheduleStatus.COMPLETED);
        verify(rolloutService).updateRollout(eq(3L), any(UpdateRolloutRequest.class), any(), any());
        verify(historyRepository).save(any(FeatureFlagScheduleHistory.class));
    }

    @Test
    @DisplayName("Execution - Archived target feature flag fails safely and records error")
    void testExecuteArchivedTargetFailsSafely() {
        testFlag.setStatus(FeatureFlagStatus.ARCHIVED);

        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(30L)
                .name("Activate Archived")
                .operationType(ScheduleOperationType.FEATURE_ACTIVATE)
                .featureFlag(testFlag)
                .status(ScheduleStatus.EXECUTING)
                .attemptCount(1)
                .maxRetries(3)
                .build();

        when(scheduleRepository.findById(30L)).thenReturn(Optional.of(schedule));

        boolean success = engine.executeSchedule(30L, false, "SYSTEM_SCHEDULER");

        assertThat(success).isFalse();
        assertThat(schedule.getStatus()).isEqualTo(ScheduleStatus.FAILED);
        assertThat(schedule.getLastErrorCode()).isEqualTo("TARGET_STATE_INVALID");
        verify(historyRepository).save(any(FeatureFlagScheduleHistory.class));
    }

    @Test
    @DisplayName("Recovery - Recovers stale executing schedules after node timeout")
    void testRecoverStaleExecutingClaims() {
        FeatureFlagSchedule stale = FeatureFlagSchedule.builder()
                .id(40L)
                .name("Crashed Worker Schedule")
                .status(ScheduleStatus.EXECUTING)
                .lastAttemptAt(Instant.parse("2026-10-15T11:40:00Z")) // 20 mins ago
                .attemptCount(1)
                .maxRetries(3)
                .build();

        when(scheduleRepository.findStaleExecutingSchedules(any(Instant.class)))
                .thenReturn(List.of(stale));

        int recovered = engine.recoverStaleExecutingClaims(5);

        assertThat(recovered).isEqualTo(1);
        assertThat(stale.getStatus()).isEqualTo(ScheduleStatus.FAILED);
        assertThat(stale.getLastErrorCode()).isEqualTo("STALE_EXECUTION_TIMEOUT");
        assertThat(stale.getNextRetryAt()).isNotNull();
        verify(scheduleRepository).save(stale);
    }
}
