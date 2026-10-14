package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.*;
import com.hyrrapp.modules.featureflag.repository.EnvironmentRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRepository;
import com.hyrrapp.modules.featureflag.repository.FeatureFlagRolloutRepository;
import com.hyrrapp.modules.featureflag.service.impl.RolloutServiceImpl;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RolloutServiceTest {

    @Mock
    private FeatureFlagRolloutRepository rolloutRepository;

    @Mock
    private FeatureFlagRepository featureFlagRepository;

    @Mock
    private EnvironmentRepository environmentRepository;

    @Mock
    private DeterministicRolloutBucketService bucketService;

    @Mock
    private SuperAdminAuditLogService auditLogService;

    @InjectMocks
    private RolloutServiceImpl rolloutService;

    private FeatureFlag sampleFlag;
    private Environment sampleEnv;
    private FeatureFlagRollout sampleRollout;

    @BeforeEach
    void setUp() {
        sampleFlag = FeatureFlag.builder()
                .id(1L)
                .name("Instant Apply")
                .flagKey("INSTANT_APPLY")
                .status(FeatureFlagStatus.ACTIVE)
                .build();

        sampleEnv = Environment.builder()
                .id(1L)
                .name("Production")
                .key("production")
                .status(EnvironmentStatus.ACTIVE)
                .build();

        sampleRollout = FeatureFlagRollout.builder()
                .id(10L)
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .name("25% User Rollout")
                .description("Initial rollout")
                .rolloutPercentage(25)
                .rolloutUnit(RolloutUnit.USER)
                .assignmentSalt("salt-1234")
                .status(RolloutStatus.DRAFT)
                .build();
    }

    @Test
    @DisplayName("Create Rollout validates percentage between 0 and 100")
    void createRollout_invalidPercentage_throwsBadRequest() {
        CreateRolloutRequest invalidLow = CreateRolloutRequest.builder()
                .featureFlagId(1L)
                .environmentId(1L)
                .name("Invalid Low")
                .rolloutPercentage(-5)
                .rolloutUnit(RolloutUnit.USER)
                .build();

        assertThatThrownBy(() -> rolloutService.createRollout(invalidLow, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class);

        CreateRolloutRequest invalidHigh = CreateRolloutRequest.builder()
                .featureFlagId(1L)
                .environmentId(1L)
                .name("Invalid High")
                .rolloutPercentage(105)
                .rolloutUnit(RolloutUnit.USER)
                .build();

        assertThatThrownBy(() -> rolloutService.createRollout(invalidHigh, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    @DisplayName("Create Rollout persists entity with DRAFT status and salt")
    void createRollout_validRequest_persistsDraft() {
        when(featureFlagRepository.findById(1L)).thenReturn(Optional.of(sampleFlag));
        when(environmentRepository.findById(1L)).thenReturn(Optional.of(sampleEnv));
        when(rolloutRepository.save(any(FeatureFlagRollout.class))).thenAnswer(invocation -> {
            FeatureFlagRollout r = invocation.getArgument(0);
            r.setId(10L);
            return r;
        });

        CreateRolloutRequest req = CreateRolloutRequest.builder()
                .featureFlagId(1L)
                .environmentId(1L)
                .name("25% User Rollout")
                .rolloutPercentage(25)
                .rolloutUnit(RolloutUnit.USER)
                .build();

        RolloutResponse response = rolloutService.createRollout(req, 1L, "admin@hyrrapp.com");

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getStatus()).isEqualTo(RolloutStatus.DRAFT);
        assertThat(response.getRolloutPercentage()).isEqualTo(25);
        assertThat(response.getAssignmentSalt()).isNotBlank();
        verify(auditLogService, times(1)).logAction(eq(1L), eq("admin@hyrrapp.com"), eq(10L), eq("INSTANT_APPLY"), anyString(), anyString());
    }

    @Test
    @DisplayName("Activate Rollout ensures only one active rollout exists per flag and environment")
    void activateRollout_enforcesUniqueActivePerFlagEnv() {
        when(rolloutRepository.findById(10L)).thenReturn(Optional.of(sampleRollout));

        FeatureFlagRollout conflictingActive = FeatureFlagRollout.builder()
                .id(20L)
                .name("Conflicting Active")
                .featureFlag(sampleFlag)
                .environment(sampleEnv)
                .status(RolloutStatus.ACTIVE)
                .build();

        when(rolloutRepository.findByFeatureFlagIdAndEnvironmentIdAndStatus(1L, 1L, RolloutStatus.ACTIVE))
                .thenReturn(Optional.of(conflictingActive));

        assertThatThrownBy(() -> rolloutService.activateRollout(10L, 1L, "admin@hyrrapp.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    @DisplayName("Lifecycle transitions: Pause, Resume, Stop, Archive adhere to strict state machine")
    void lifecycleTransitions_succeed() {
        sampleRollout.setStatus(RolloutStatus.ACTIVE);
        when(rolloutRepository.findById(10L)).thenReturn(Optional.of(sampleRollout));
        when(rolloutRepository.save(any(FeatureFlagRollout.class))).thenAnswer(i -> i.getArgument(0));

        // 1. Pause
        RolloutResponse paused = rolloutService.pauseRollout(10L, 1L, "admin@hyrrapp.com");
        assertThat(paused.getStatus()).isEqualTo(RolloutStatus.PAUSED);

        // 2. Resume
        when(rolloutRepository.findByFeatureFlagIdAndEnvironmentIdAndStatus(1L, 1L, RolloutStatus.ACTIVE))
                .thenReturn(Optional.empty());
        RolloutResponse resumed = rolloutService.resumeRollout(10L, 1L, "admin@hyrrapp.com");
        assertThat(resumed.getStatus()).isEqualTo(RolloutStatus.ACTIVE);

        // 3. Stop
        RolloutResponse stopped = rolloutService.stopRollout(10L, 1L, "admin@hyrrapp.com");
        assertThat(stopped.getStatus()).isEqualTo(RolloutStatus.STOPPED);

        // 4. Archive
        RolloutResponse archived = rolloutService.archiveRollout(10L, 1L, "admin@hyrrapp.com");
        assertThat(archived.getStatus()).isEqualTo(RolloutStatus.ARCHIVED);
    }

    @Test
    @DisplayName("Preview rollout calculates deterministic bucket and checks eligibility")
    void previewRollout_calculatesBucketCorrectly() {
        sampleRollout.setStatus(RolloutStatus.ACTIVE);
        when(rolloutRepository.findById(10L)).thenReturn(Optional.of(sampleRollout));
        when(bucketService.calculateBucket(sampleRollout.getAssignmentSalt(), "USER", "user_100"))
                .thenReturn(1500);
        when(bucketService.isBucketEligible(1500, 25)).thenReturn(true);

        RolloutPreviewRequest req = RolloutPreviewRequest.builder()
                .subjectId("user_100")
                .rolloutUnit(RolloutUnit.USER)
                .build();

        RolloutPreviewResponse preview = rolloutService.previewRollout(10L, req);

        assertThat(preview.getBucket()).isEqualTo(1500);
        assertThat(preview.isEligible()).isTrue();
        assertThat(preview.getReason()).contains("bucket 1500 / 10000");
    }
}
