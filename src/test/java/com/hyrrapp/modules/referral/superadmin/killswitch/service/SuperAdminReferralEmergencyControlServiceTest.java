package com.hyrrapp.modules.referral.superadmin.killswitch.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.*;
import com.hyrrapp.modules.referral.superadmin.killswitch.entity.ReferralEmergencyControlAuditEntity;
import com.hyrrapp.modules.referral.superadmin.killswitch.entity.ReferralEmergencyControlEntity;
import com.hyrrapp.modules.referral.superadmin.killswitch.exception.ReferralEmergencySuspensionException;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlAction;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import com.hyrrapp.modules.referral.superadmin.killswitch.repository.ReferralEmergencyControlAuditRepository;
import com.hyrrapp.modules.referral.superadmin.killswitch.repository.ReferralEmergencyControlRepository;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.impl.ReferralEmergencyControlServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 85: Referral Emergency Control & Kill Switch Service Tests")
class SuperAdminReferralEmergencyControlServiceTest {

    @Mock
    private ReferralEmergencyControlRepository controlRepository;

    @Mock
    private ReferralEmergencyControlAuditRepository auditRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @InjectMocks
    private ReferralEmergencyControlServiceImpl emergencyService;

    private Authentication superAdminAuth;
    private UserPrincipal superAdminPrincipal;

    @BeforeEach
    void setUp() {
        superAdminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("superadmin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")))
                .build();
        superAdminAuth = new UsernamePasswordAuthenticationToken(
                superAdminPrincipal, null, superAdminPrincipal.getAuthorities()
        );

        when(controlRepository.findByActiveTrue()).thenReturn(new ArrayList<>());
        when(controlRepository.findAll()).thenReturn(new ArrayList<>());
    }

    @Test
    @DisplayName("Should return summary of emergency controls and active indicators")
    void shouldReturnControlsSummary() {
        ReferralEmergencyControlEntity globalSuspension = ReferralEmergencyControlEntity.builder()
                .id(1L)
                .controlType(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION)
                .scope(EmergencyControlScope.GLOBAL)
                .active(false)
                .version(1L)
                .build();

        ReferralEmergencyControlEntity creditKillSwitch = ReferralEmergencyControlEntity.builder()
                .id(2L)
                .controlType(ReferralEmergencyControlType.CREDIT_ISSUANCE)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .reason("Critical ledger anomaly detected")
                .incidentReference("INC-8899")
                .version(1L)
                .build();

        when(controlRepository.findAll()).thenReturn(List.of(globalSuspension, creditKillSwitch));

        EmergencyControlsSummaryDto summary = emergencyService.getControlsSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.isGlobalSuspensionActive()).isFalse();
        assertThat(summary.getTotalActiveControls()).isEqualTo(1);
        assertThat(summary.getGlobalControlsActive()).isEqualTo(1);
        assertThat(summary.getActiveControls()).hasSize(1);
        assertThat(summary.getActiveControls().get(0).getControlType()).isEqualTo(ReferralEmergencyControlType.CREDIT_ISSUANCE);
    }

    @Test
    @DisplayName("Should preview operational impact accurately for Credit Issuance")
    void shouldPreviewOperationalImpactForCreditIssuance() {
        EmergencyControlImpactDto impact = emergencyService.previewImpact(
                ReferralEmergencyControlType.CREDIT_ISSUANCE,
                EmergencyControlScope.GLOBAL,
                null
        );

        assertThat(impact).isNotNull();
        assertThat(impact.getControlType()).isEqualTo(ReferralEmergencyControlType.CREDIT_ISSUANCE);
        assertThat(impact.getImpactSeverity()).isEqualTo("CRITICAL");
        assertThat(impact.getBlockedOperations()).isNotEmpty();
        assertThat(impact.getPreservedOperations()).isNotEmpty();
    }

    @Test
    @DisplayName("Should activate emergency control with audit record and cache update")
    void shouldActivateEmergencyControl() {
        ActivateEmergencyControlRequest request = ActivateEmergencyControlRequest.builder()
                .controlType(ReferralEmergencyControlType.REWARD_QUALIFICATION)
                .scope(EmergencyControlScope.GLOBAL)
                .reason("Emergency audit on reward qualification rules")
                .incidentReference("INC-9901")
                .build();

        ReferralEmergencyControlEntity savedEntity = ReferralEmergencyControlEntity.builder()
                .id(10L)
                .controlType(ReferralEmergencyControlType.REWARD_QUALIFICATION)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .reason(request.getReason())
                .incidentReference(request.getIncidentReference())
                .activatedByUserId(1L)
                .activatedByEmail("superadmin@hyrrapp.com")
                .activatedAt(LocalDateTime.now())
                .version(1L)
                .build();

        when(controlRepository.findByControlTypeAndScopeAndTargetCampaignId(
                ReferralEmergencyControlType.REWARD_QUALIFICATION, EmergencyControlScope.GLOBAL, null))
                .thenReturn(Optional.empty());
        when(controlRepository.save(any(ReferralEmergencyControlEntity.class))).thenReturn(savedEntity);

        EmergencyControlStatusDto result = emergencyService.activateControl(request, superAdminAuth);

        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.isActive()).isTrue();
        assertThat(result.getControlType()).isEqualTo(ReferralEmergencyControlType.REWARD_QUALIFICATION);

        verify(auditRepository, times(1)).save(any(ReferralEmergencyControlAuditEntity.class));
    }

    @Test
    @DisplayName("Should validate reason length on activation")
    void shouldRejectActivationWithShortReason() {
        ActivateEmergencyControlRequest request = ActivateEmergencyControlRequest.builder()
                .controlType(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION)
                .scope(EmergencyControlScope.GLOBAL)
                .reason("bad")
                .build();

        assertThatThrownBy(() -> emergencyService.activateControl(request, superAdminAuth))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("at least 5 characters");
    }

    @Test
    @DisplayName("Should validate target campaign ID when scope is CAMPAIGN_SPECIFIC")
    void shouldRequireTargetCampaignForCampaignSpecificScope() {
        ActivateEmergencyControlRequest request = ActivateEmergencyControlRequest.builder()
                .controlType(ReferralEmergencyControlType.CAMPAIGN_PARTICIPATION)
                .scope(EmergencyControlScope.CAMPAIGN_SPECIFIC)
                .reason("Fraudulent activity on single campaign")
                .targetCampaignId(null)
                .build();

        assertThatThrownBy(() -> emergencyService.activateControl(request, superAdminAuth))
                .isInstanceOf(ReferralValidationException.class)
                .hasMessageContaining("Target campaign ID is required");
    }

    @Test
    @DisplayName("Should deactivate emergency control when version matches")
    void shouldDeactivateEmergencyControlSuccessfully() {
        ReferralEmergencyControlEntity activeControl = ReferralEmergencyControlEntity.builder()
                .id(20L)
                .controlType(ReferralEmergencyControlType.NEW_REFERRAL_SUBMISSIONS)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .reason("Spam attack detected")
                .version(3L)
                .build();

        when(controlRepository.findById(20L)).thenReturn(Optional.of(activeControl));
        when(controlRepository.save(any(ReferralEmergencyControlEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DeactivateEmergencyControlRequest req = DeactivateEmergencyControlRequest.builder()
                .reason("Threat neutralized and CAPTCHA re-enabled")
                .incidentReference("INC-1234")
                .expectedVersion(3L)
                .build();

        EmergencyControlStatusDto result = emergencyService.deactivateControl(20L, req, superAdminAuth);

        assertThat(result).isNotNull();
        assertThat(result.isActive()).isFalse();
        assertThat(result.getDeactivatedByEmail()).isEqualTo("superadmin@hyrrapp.com");

        verify(auditRepository, times(1)).save(argThat(audit ->
                audit.getAction() == EmergencyControlAction.DEACTIVATED &&
                        Boolean.FALSE.equals(audit.getNewStateActive())
        ));
    }

    @Test
    @DisplayName("Should reject deactivation on optimistic locking version conflict")
    void shouldRejectDeactivationOnVersionMismatch() {
        ReferralEmergencyControlEntity control = ReferralEmergencyControlEntity.builder()
                .id(20L)
                .controlType(ReferralEmergencyControlType.CREDIT_ISSUANCE)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .version(5L)
                .build();

        when(controlRepository.findById(20L)).thenReturn(Optional.of(control));

        DeactivateEmergencyControlRequest req = DeactivateEmergencyControlRequest.builder()
                .reason("Deactivating control now")
                .expectedVersion(4L) // Stale version
                .build();

        assertThatThrownBy(() -> emergencyService.deactivateControl(20L, req, superAdminAuth))
                .isInstanceOf(ReferralConflictException.class)
                .hasMessageContaining("concurrently modified");
    }

    @Test
    @DisplayName("assertOperationAllowed should throw ReferralEmergencySuspensionException when control is active")
    void shouldThrowWhenOperationIsSuspended() {
        ReferralEmergencyControlEntity activeCreditControl = ReferralEmergencyControlEntity.builder()
                .id(1L)
                .controlType(ReferralEmergencyControlType.CREDIT_ISSUANCE)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .reason("Ledger maintenance in progress")
                .build();

        when(controlRepository.findByActiveTrue()).thenReturn(List.of(activeCreditControl));
        emergencyService.init();

        assertThatThrownBy(() -> emergencyService.assertOperationAllowed(ReferralEmergencyControlType.CREDIT_ISSUANCE, null))
                .isInstanceOf(ReferralEmergencySuspensionException.class)
                .hasMessageContaining("temporarily suspended due to an active emergency governance control");
    }

    @Test
    @DisplayName("assertOperationAllowed should allow operation when kill switch is inactive")
    void shouldAllowOperationWhenKillSwitchInactive() {
        when(controlRepository.findByActiveTrue()).thenReturn(Collections.emptyList());
        emergencyService.init();

        // Should complete without throwing exception
        emergencyService.assertOperationAllowed(ReferralEmergencyControlType.CREDIT_ISSUANCE, null);
    }

    @Test
    @DisplayName("Global referral suspension should block all referral sub-operations")
    void globalSuspensionShouldBlockAllSubOperations() {
        ReferralEmergencyControlEntity globalSuspension = ReferralEmergencyControlEntity.builder()
                .id(1L)
                .controlType(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION)
                .scope(EmergencyControlScope.GLOBAL)
                .active(true)
                .reason("Emergency platform downtime")
                .build();

        when(controlRepository.findByActiveTrue()).thenReturn(List.of(globalSuspension));
        emergencyService.init();

        assertThat(emergencyService.isGlobalSuspensionActive()).isTrue();

        assertThatThrownBy(() -> emergencyService.assertOperationAllowed(ReferralEmergencyControlType.NEW_REFERRAL_SUBMISSIONS, 100L))
                .isInstanceOf(ReferralEmergencySuspensionException.class)
                .hasMessageContaining("temporarily suspended due to an active emergency governance control");

        assertThatThrownBy(() -> emergencyService.assertOperationAllowed(ReferralEmergencyControlType.REWARD_QUALIFICATION, 100L))
                .isInstanceOf(ReferralEmergencySuspensionException.class);
    }

    @Test
    @DisplayName("Campaign-specific kill switch should only block target campaign")
    void campaignSpecificControlShouldOnlyBlockTargetCampaign() {
        ReferralEmergencyControlEntity campaignControl = ReferralEmergencyControlEntity.builder()
                .id(5L)
                .controlType(ReferralEmergencyControlType.CAMPAIGN_PARTICIPATION)
                .scope(EmergencyControlScope.CAMPAIGN_SPECIFIC)
                .targetCampaignId(42L)
                .active(true)
                .reason("Specific campaign under investigation")
                .build();

        when(controlRepository.findByActiveTrue()).thenReturn(List.of(campaignControl));
        emergencyService.init();

        // Campaign 42 should be blocked
        assertThatThrownBy(() -> emergencyService.assertOperationAllowed(ReferralEmergencyControlType.CAMPAIGN_PARTICIPATION, 42L))
                .isInstanceOf(ReferralEmergencySuspensionException.class)
                .hasMessageContaining("temporarily suspended due to an active emergency governance control")
                .hasMessageContaining("Campaign #42");

        // Campaign 99 should NOT be blocked
        emergencyService.assertOperationAllowed(ReferralEmergencyControlType.CAMPAIGN_PARTICIPATION, 99L);
    }

    @Test
    @DisplayName("Audit history should return paginated audit entries")
    void shouldReturnPaginatedAuditHistory() {
        ReferralEmergencyControlAuditEntity audit = ReferralEmergencyControlAuditEntity.builder()
                .id(100L)
                .controlId(1L)
                .controlType(ReferralEmergencyControlType.GLOBAL_REFERRAL_SUSPENSION)
                .scope(EmergencyControlScope.GLOBAL)
                .action(EmergencyControlAction.ACTIVATED)
                .reason("Audit test")
                .operatorEmail("superadmin@hyrrapp.com")
                .previousStateActive(false)
                .newStateActive(true)
                .createdAt(LocalDateTime.now())
                .build();

        when(auditRepository.findAllByOrderByCreatedAtDesc(any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(audit)));

        Page<EmergencyControlAuditDto> page = emergencyService.getControlAuditHistory(PageRequest.of(0, 10));

        assertThat(page).isNotNull();
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getAction()).isEqualTo(EmergencyControlAction.ACTIVATED);
        assertThat(page.getContent().get(0).getOperatorEmail()).isEqualTo("superadmin@hyrrapp.com");
    }
}

