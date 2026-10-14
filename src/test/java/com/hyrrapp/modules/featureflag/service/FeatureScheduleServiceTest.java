package com.hyrrapp.modules.featureflag.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.impl.FeatureScheduleServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FeatureScheduleServiceTest {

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
    private FeatureScheduleTimeService timeService;

    @Mock
    private FeatureScheduleExecutionEngine executionEngine;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    private ObjectMapper objectMapper;
    private FeatureScheduleServiceImpl scheduleService;
    private Clock fixedClock;

    private FeatureFlag testFlag;
    private Environment testEnv;
    private FeatureFlagRollout testRollout;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        fixedClock = Clock.fixed(Instant.parse("2026-10-15T12:00:00Z"), ZoneOffset.UTC);

        scheduleService = new FeatureScheduleServiceImpl(
                scheduleRepository,
                historyRepository,
                featureFlagRepository,
                environmentRepository,
                rolloutRepository,
                timeService,
                executionEngine,
                auditLogService,
                objectMapper
        );
        scheduleService.setClock(fixedClock);

        testFlag = FeatureFlag.builder()
                .id(1L)
                .name("AI Matcher")
                .flagKey("AI_MATCHER")
                .status(FeatureFlagStatus.ACTIVE)
                .enabled(true)
                .build();

        testEnv = Environment.builder()
                .id(2L)
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        testRollout = FeatureFlagRollout.builder()
                .id(3L)
                .name("Gradual Matcher")
                .featureFlag(testFlag)
                .environment(testEnv)
                .rolloutPercentage(20)
                .status(RolloutStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Create - Successfully creates a feature activation schedule")
    void testCreateScheduleSuccess() {
        CreateFeatureScheduleRequest req = CreateFeatureScheduleRequest.builder()
                .name("Activate AI Matcher")
                .operationType(ScheduleOperationType.FEATURE_ACTIVATE)
                .featureFlagId(1L)
                .environmentId(2L)
                .localDateTime("2026-10-16T10:00:00")
                .timezone("Asia/Kolkata")
                .build();

        Instant targetInstant = Instant.parse("2026-10-16T04:30:00Z");

        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(testFlag));
        when(environmentRepository.findById(2L)).thenReturn(Optional.of(testEnv));
        when(timeService.resolveScheduledInstant(null, "2026-10-16T10:00:00", "Asia/Kolkata"))
                .thenReturn(targetInstant);

        when(scheduleRepository.save(any(FeatureFlagSchedule.class))).thenAnswer(invocation -> {
            FeatureFlagSchedule s = invocation.getArgument(0);
            s.setId(101L);
            return s;
        });

        FeatureScheduleResponse resp = scheduleService.createSchedule(req, 99L, "admin@hyrrapp.com");

        assertThat(resp).isNotNull();
        assertThat(resp.getId()).isEqualTo(101L);
        assertThat(resp.getName()).isEqualTo("Activate AI Matcher");
        assertThat(resp.getStatus()).isEqualTo(ScheduleStatus.SCHEDULED);
        verify(auditLogService, times(1)).logAction(eq(99L), eq("admin@hyrrapp.com"), eq(101L), eq("AI_MATCHER"), eq("FEATURE_SCHEDULE_CREATED"), any());
    }

    @Test
    @DisplayName("Create - Rejects schedule for archived feature flag")
    void testCreateScheduleArchivedFlag() {
        testFlag.setStatus(FeatureFlagStatus.ARCHIVED);
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(testFlag));

        CreateFeatureScheduleRequest req = CreateFeatureScheduleRequest.builder()
                .name("Activate Archived")
                .operationType(ScheduleOperationType.FEATURE_ACTIVATE)
                .featureFlagId(1L)
                .timezone("UTC")
                .build();

        assertThatThrownBy(() -> scheduleService.createSchedule(req, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot create a schedule for an archived feature flag");
    }

    @Test
    @DisplayName("Create - Validates rollout percentage in payload for ROLLOUT_PERCENTAGE_UPDATE")
    void testCreateScheduleInvalidRolloutPercentage() {
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(testFlag));
        when(rolloutRepository.findById(3L)).thenReturn(Optional.of(testRollout));

        CreateFeatureScheduleRequest req = CreateFeatureScheduleRequest.builder()
                .name("Update Rollout")
                .operationType(ScheduleOperationType.ROLLOUT_PERCENTAGE_UPDATE)
                .featureFlagId(1L)
                .rolloutId(3L)
                .timezone("UTC")
                .payload(Map.of("rolloutPercentage", 150)) // invalid percentage > 100
                .build();

        assertThatThrownBy(() -> scheduleService.createSchedule(req, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Rollout percentage must be between 0 and 100");
    }

    @Test
    @DisplayName("Cancel - Successfully cancels a SCHEDULED schedule")
    void testCancelScheduleSuccess() {
        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(10L)
                .name("Pending Launch")
                .status(ScheduleStatus.SCHEDULED)
                .featureFlag(testFlag)
                .build();

        when(scheduleRepository.findById(10L)).thenReturn(Optional.of(schedule));
        when(scheduleRepository.save(any(FeatureFlagSchedule.class))).thenAnswer(i -> i.getArgument(0));

        FeatureScheduleResponse resp = scheduleService.cancelSchedule(10L, 1L, "admin@hyrrapp.com");

        assertThat(resp.getStatus()).isEqualTo(ScheduleStatus.CANCELLED);
        verify(auditLogService).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(10L), eq("AI_MATCHER"), eq("FEATURE_SCHEDULE_CANCELLED"), any());
    }

    @Test
    @DisplayName("Cancel - Rejects cancelling a COMPLETED schedule")
    void testCancelCompletedScheduleFails() {
        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(10L)
                .name("Completed Launch")
                .status(ScheduleStatus.COMPLETED)
                .featureFlag(testFlag)
                .build();

        when(scheduleRepository.findById(10L)).thenReturn(Optional.of(schedule));

        assertThatThrownBy(() -> scheduleService.cancelSchedule(10L, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot cancel a schedule with status COMPLETED");
    }

    @Test
    @DisplayName("Retry - Successfully retries an eligible FAILED schedule")
    void testRetryScheduleSuccess() {
        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(10L)
                .name("Failed Launch")
                .status(ScheduleStatus.FAILED)
                .featureFlag(testFlag)
                .attemptCount(1)
                .maxRetries(3)
                .build();

        when(scheduleRepository.findById(10L)).thenReturn(Optional.of(schedule));

        FeatureScheduleResponse resp = scheduleService.retrySchedule(10L, 1L, "admin@hyrrapp.com");

        assertThat(resp).isNotNull();
        verify(executionEngine).executeSchedule(10L, true, "admin@hyrrapp.com");
    }

    @Test
    @DisplayName("Retry - Rejects retrying a non-failed schedule")
    void testRetryNonFailedScheduleFails() {
        FeatureFlagSchedule schedule = FeatureFlagSchedule.builder()
                .id(10L)
                .name("Active Launch")
                .status(ScheduleStatus.SCHEDULED)
                .featureFlag(testFlag)
                .build();

        when(scheduleRepository.findById(10L)).thenReturn(Optional.of(schedule));

        assertThatThrownBy(() -> scheduleService.retrySchedule(10L, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only FAILED schedules can be retried");
    }

    @Test
    @DisplayName("Stats - Aggregates correct summary statistics")
    void testGetScheduleStats() {
        when(scheduleRepository.count()).thenReturn(15L);
        when(scheduleRepository.countUpcomingSchedules(any())).thenReturn(5L);
        when(scheduleRepository.countByStatus(ScheduleStatus.COMPLETED)).thenReturn(6L);
        when(scheduleRepository.countByStatus(ScheduleStatus.FAILED)).thenReturn(2L);
        when(scheduleRepository.countByStatus(ScheduleStatus.DRAFT)).thenReturn(1L);
        when(scheduleRepository.countByStatus(ScheduleStatus.CANCELLED)).thenReturn(1L);

        FeatureScheduleStatsResponse stats = scheduleService.getScheduleStats();

        assertThat(stats.getTotalSchedules()).isEqualTo(15L);
        assertThat(stats.getUpcomingSchedules()).isEqualTo(5L);
        assertThat(stats.getCompletedSchedules()).isEqualTo(6L);
        assertThat(stats.getFailedSchedules()).isEqualTo(2L);
    }
}
