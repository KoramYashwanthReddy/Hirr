package com.hyrrapp.modules.anomaly.service;

import com.hyrrapp.modules.anomaly.dto.*;
import com.hyrrapp.modules.anomaly.entity.ReferralAnomalyFindingEntity;
import com.hyrrapp.modules.anomaly.entity.ReferralAnomalyRuleEntity;
import com.hyrrapp.modules.anomaly.entity.ReferralContextObservationEntity;
import com.hyrrapp.modules.anomaly.model.*;
import com.hyrrapp.modules.anomaly.repository.ReferralAnomalyFindingRepository;
import com.hyrrapp.modules.anomaly.repository.ReferralAnomalyRuleRepository;
import com.hyrrapp.modules.anomaly.repository.ReferralContextObservationRepository;
import com.hyrrapp.modules.anomaly.service.impl.ReferralAnomalyDetectionServiceImpl;
import com.hyrrapp.modules.anomaly.util.DeviceSignalNormalizer;
import com.hyrrapp.modules.anomaly.util.TrustedNetworkResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 24: Referral Anomaly Detection Service Tests")
class ReferralAnomalyDetectionServiceTest {

    @Mock
    private ReferralAnomalyRuleRepository ruleRepository;

    @Mock
    private ReferralContextObservationRepository observationRepository;

    @Mock
    private ReferralAnomalyFindingRepository findingRepository;

    private TrustedNetworkResolver networkResolver;
    private DeviceSignalNormalizer deviceNormalizer;
    private ReferralAnomalyDetectionServiceImpl anomalyService;

    @BeforeEach
    void setUp() {
        networkResolver = new TrustedNetworkResolver("127.0.0.1,::1", "test-secret-key-12345", "v1");
        deviceNormalizer = new DeviceSignalNormalizer(networkResolver);

        anomalyService = new ReferralAnomalyDetectionServiceImpl(
                ruleRepository,
                observationRepository,
                findingRepository,
                networkResolver,
                deviceNormalizer
        );
    }

    @Test
    @DisplayName("Classifies NEW_CONTEXT on first observation of subject")
    void shouldClassifyNewContextOnFirstObservation() {
        when(observationRepository.findBySubjectIdAndObservedAtAfterOrderByObservedAtDesc(eq("usr-new"), any()))
                .thenReturn(Collections.emptyList());
        when(ruleRepository.findActiveRulesForActivity(any())).thenReturn(Collections.emptyList());

        AnomalyEvaluationRequest req = AnomalyEvaluationRequest.builder()
                .subjectId("usr-new")
                .rawIp("198.51.100.10")
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0.0.0")
                .activityType("REFERRAL_SUBMISSION")
                .build();

        AnomalyEvaluationResponse resp = anomalyService.evaluateAnomaly(req);

        assertThat(resp.getContextClassification()).isEqualTo(ContextClassification.NEW_CONTEXT);
        assertThat(resp.getBrowserFamily()).isEqualTo("Chrome");
        assertThat(resp.getDeviceCategory()).isEqualTo(DeviceCategory.DESKTOP);
        assertThat(resp.isElevatedConcern()).isFalse();
        verify(observationRepository).save(any(ReferralContextObservationEntity.class));
    }

    @Test
    @DisplayName("Classifies KNOWN_CONTEXT when subsequent activity matches baseline context")
    void shouldClassifyKnownContextWhenSignalsMatch() {
        ReferralContextObservationEntity prev = ReferralContextObservationEntity.builder()
                .subjectId("usr-known")
                .browserFamily("Chrome")
                .deviceCategory(DeviceCategory.DESKTOP)
                .networkPrefix("198.51.100.0/24")
                .build();

        when(observationRepository.findBySubjectIdAndObservedAtAfterOrderByObservedAtDesc(eq("usr-known"), any()))
                .thenReturn(List.of(prev));
        when(ruleRepository.findActiveRulesForActivity(any())).thenReturn(Collections.emptyList());

        AnomalyEvaluationRequest req = AnomalyEvaluationRequest.builder()
                .subjectId("usr-known")
                .rawIp("198.51.100.25") // same /24 prefix
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0.0.0")
                .activityType("REFERRAL_SUBMISSION")
                .build();

        AnomalyEvaluationResponse resp = anomalyService.evaluateAnomaly(req);

        assertThat(resp.getContextClassification()).isEqualTo(ContextClassification.KNOWN_CONTEXT);
        assertThat(resp.isElevatedConcern()).isFalse();
    }

    @Test
    @DisplayName("Detects CHANGED_CONTEXT and triggers DEVICE_CONTEXT_CHANGE rule finding")
    void shouldDetectChangedContextAndTriggerDeviceShiftRule() {
        ReferralContextObservationEntity prev = ReferralContextObservationEntity.builder()
                .subjectId("usr-shift")
                .browserFamily("Safari")
                .deviceCategory(DeviceCategory.MOBILE)
                .networkPrefix("198.51.100.0/24")
                .build();

        ReferralAnomalyRuleEntity rule = ReferralAnomalyRuleEntity.builder()
                .id(1L)
                .ruleCode("RULE_DEVICE_CONTEXT_SHIFT")
                .ruleName("Device Shift Rule")
                .anomalyCategory(AnomalyCategory.DEVICE_CONTEXT_CHANGE)
                .severity(AnomalySeverity.LOW)
                .applicableActivity("ALL")
                .windowSeconds(3600)
                .thresholdValue(1.0)
                .enabled(true)
                .build();

        when(observationRepository.findBySubjectIdAndObservedAtAfterOrderByObservedAtDesc(eq("usr-shift"), any()))
                .thenReturn(List.of(prev));
        when(ruleRepository.findActiveRulesForActivity(any())).thenReturn(List.of(rule));
        when(findingRepository.findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(eq("usr-shift"), eq("RULE_DEVICE_CONTEXT_SHIFT"), any()))
                .thenReturn(Optional.empty());

        AnomalyEvaluationRequest req = AnomalyEvaluationRequest.builder()
                .subjectId("usr-shift")
                .rawIp("203.0.113.50") // Different IP & different desktop browser
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Firefox/121.0")
                .activityType("REFERRAL_SUBMISSION")
                .build();

        AnomalyEvaluationResponse resp = anomalyService.evaluateAnomaly(req);

        assertThat(resp.getContextClassification()).isEqualTo(ContextClassification.CHANGED_CONTEXT);
        assertThat(resp.getFindings()).hasSize(1);
        assertThat(resp.getFindings().get(0).getAnomalyCategory()).isEqualTo(AnomalyCategory.DEVICE_CONTEXT_CHANGE);
        verify(findingRepository).save(any(ReferralAnomalyFindingEntity.class));
    }

    @Test
    @DisplayName("Detects SHARED_DEVICE_CONTEXT when identical client token spans multiple accounts")
    void shouldDetectSharedDeviceContextAcrossMultipleAccounts() {
        ReferralAnomalyRuleEntity rule = ReferralAnomalyRuleEntity.builder()
                .id(2L)
                .ruleCode("RULE_SHARED_DEVICE_CONTEXT")
                .ruleName("Shared Device Rule")
                .anomalyCategory(AnomalyCategory.SHARED_DEVICE_CONTEXT)
                .severity(AnomalySeverity.HIGH)
                .applicableActivity("ALL")
                .windowSeconds(86400)
                .thresholdValue(3.0)
                .enabled(true)
                .build();

        when(observationRepository.findBySubjectIdAndObservedAtAfterOrderByObservedAtDesc(any(), any()))
                .thenReturn(Collections.emptyList());
        when(ruleRepository.findActiveRulesForActivity(any())).thenReturn(List.of(rule));
        when(observationRepository.countDistinctSubjectsByClientIdHmacSince(any(), any()))
                .thenReturn(4L); // Exceeds threshold of 3.0
        when(findingRepository.findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(any(), eq("RULE_SHARED_DEVICE_CONTEXT"), any()))
                .thenReturn(Optional.empty());

        AnomalyEvaluationRequest req = AnomalyEvaluationRequest.builder()
                .subjectId("usr-shared-dev")
                .rawClientId("client-hardware-token-abc")
                .activityType("REFERRAL_SUBMISSION")
                .build();

        AnomalyEvaluationResponse resp = anomalyService.evaluateAnomaly(req);

        assertThat(resp.isElevatedConcern()).isTrue();
        assertThat(resp.getFindings()).hasSize(1);
        assertThat(resp.getFindings().get(0).getSeverity()).isEqualTo(AnomalySeverity.HIGH);
        assertThat(resp.getFindings().get(0).getAnomalyCategory()).isEqualTo(AnomalyCategory.SHARED_DEVICE_CONTEXT);
    }

    @Test
    @DisplayName("Idempotency: avoids duplicate finding insertion when rule already fired in window")
    void shouldAvoidDuplicateFindingWhenAlreadyRecordedInWindow() {
        ReferralAnomalyRuleEntity rule = ReferralAnomalyRuleEntity.builder()
                .id(3L)
                .ruleCode("RULE_NETWORK_CONTEXT_REUSE")
                .ruleName("Network Reuse Rule")
                .anomalyCategory(AnomalyCategory.NETWORK_CONTEXT_REUSE)
                .severity(AnomalySeverity.MEDIUM)
                .windowSeconds(3600)
                .thresholdValue(5.0)
                .enabled(true)
                .build();

        ReferralAnomalyFindingEntity existingFinding = ReferralAnomalyFindingEntity.builder()
                .id(100L)
                .findingReference("ANM-EXISTING")
                .subjectId("usr-idem")
                .ruleCode("RULE_NETWORK_CONTEXT_REUSE")
                .anomalyCategory(AnomalyCategory.NETWORK_CONTEXT_REUSE)
                .severity(AnomalySeverity.MEDIUM)
                .build();

        when(observationRepository.findBySubjectIdAndObservedAtAfterOrderByObservedAtDesc(any(), any()))
                .thenReturn(Collections.emptyList());
        when(ruleRepository.findActiveRulesForActivity(any())).thenReturn(List.of(rule));
        when(findingRepository.findFirstBySubjectIdAndRuleCodeAndDetectedAtAfter(eq("usr-idem"), eq("RULE_NETWORK_CONTEXT_REUSE"), any()))
                .thenReturn(Optional.of(existingFinding));

        AnomalyEvaluationRequest req = AnomalyEvaluationRequest.builder()
                .subjectId("usr-idem")
                .rawIp("198.51.100.5")
                .activityType("REFERRAL_SUBMISSION")
                .build();

        AnomalyEvaluationResponse resp = anomalyService.evaluateAnomaly(req);

        assertThat(resp.getFindings()).hasSize(1);
        assertThat(resp.getFindings().get(0).getFindingReference()).isEqualTo("ANM-EXISTING");
        verify(findingRepository, never()).save(any(ReferralAnomalyFindingEntity.class));
    }

    @Test
    @DisplayName("Purges expired observations under retention policy")
    void shouldPurgeExpiredObservations() {
        when(observationRepository.deleteExpiredObservations(any())).thenReturn(42);

        int purged = anomalyService.purgeExpiredObservations();

        assertThat(purged).isEqualTo(42);
        verify(observationRepository).deleteExpiredObservations(any());
    }
}

