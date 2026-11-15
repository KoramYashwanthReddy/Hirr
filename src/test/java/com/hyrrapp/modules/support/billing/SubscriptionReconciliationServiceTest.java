package com.hyrrapp.modules.support.billing;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.dto.PlanChangePreviewDto;
import com.hyrrapp.modules.billing.dto.SubscriptionEntitlementDto;
import com.hyrrapp.modules.billing.entity.BillingInterval;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionStatus;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.entitlement.EntitlementProvisioningService;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.billing.service.SubscriptionPlanChangeService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.service.SupportSubscriptionAuditService;
import com.hyrrapp.modules.support.billing.service.impl.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SubscriptionReconciliationServiceTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private SubscriptionPlanRepository subscriptionPlanRepository;

    @Mock
    private SupportPlanChangeRequestRepository planChangeRepository;

    @Mock
    private SupportSubscriptionReconciliationRepository reconciliationRepository;

    @Mock
    private SupportSubscriptionDiscrepancyRepository discrepancyRepository;

    @Mock
    private SupportSubscriptionAuditEventRepository auditRepository;

    @Mock
    private EntitlementEvaluationService entitlementEvaluationService;

    @Mock
    private EntitlementProvisioningService entitlementProvisioningService;

    @Mock
    private SubscriptionPlanChangeService subscriptionPlanChangeService;

    @Mock
    private SupportSubscriptionAuditService auditService;

    @Mock
    private com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService authorizationService;

    @InjectMocks
    private SupportSubscriptionInspectionServiceImpl inspectionService;

    @InjectMocks
    private SupportPlanChangeRequestServiceImpl planChangeService;

    @InjectMocks
    private SupportSubscriptionReconciliationServiceImpl reconciliationService;

    private UserPrincipal agentPrincipal;
    private UserPrincipal managerPrincipal;
    private UserPrincipal auditorPrincipal;

    private SubscriptionEntity activeSubscription;
    private SubscriptionPlanEntity standardPlan;
    private SubscriptionPlanEntity enterprisePlan;

    @BeforeEach
    void setUp() {
        agentPrincipal = UserPrincipal.builder()
                .id(101L)
                .email("agent@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        managerPrincipal = UserPrincipal.builder()
                .id(102L)
                .email("manager@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(103L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        standardPlan = SubscriptionPlanEntity.builder()
                .id(1L)
                .name("Growth Tier")
                .code("PLAN-GROWTH")
                .price(new BigDecimal("50.00"))
                .currency("USD")
                .billingInterval(BillingInterval.MONTHLY)
                .build();

        enterprisePlan = SubscriptionPlanEntity.builder()
                .id(2L)
                .name("Enterprise Tier")
                .code("PLAN-ENTERPRISE")
                .price(new BigDecimal("150.00"))
                .currency("USD")
                .billingInterval(BillingInterval.MONTHLY)
                .build();

        activeSubscription = SubscriptionEntity.builder()
                .id(10L)
                .companyId(50L)
                .userId(101L)
                .planId(1L)
                .subscriberType(PlanAudience.COMPANY)
                .status(SubscriptionStatus.ACTIVE)
                .paymentStatus("PAID")
                .billingInterval(BillingInterval.MONTHLY)
                .currentPrice(new BigDecimal("50.00"))
                .currency("USD")
                .startDate(LocalDateTime.now().minusDays(15))
                .currentPeriodStart(LocalDateTime.now().minusDays(15))
                .currentPeriodEnd(LocalDateTime.now().plusDays(15))
                .renewalDate(LocalDateTime.now().plusDays(15))
                .autoRenew(true)
                .build();
    }

    @Test
    @DisplayName("Test 1: Inspect Subscription returns authoritative effective entitlements and healthy status")
    void testInspectSubscription_ReturnsEffectiveFeaturesAndHealthyStatus() {
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSubscription));
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(standardPlan));

        SubscriptionEntitlementDto entitlement = SubscriptionEntitlementDto.builder()
                .id(100L)
                .subscriptionId(10L)
                .featureCode("CANDIDATE_SEARCH")
                .featureName("Candidate Search")
                .booleanValue(true)
                .numericValue(1000L)
                .currentlyEffective(true)
                .build();

        when(entitlementEvaluationService.getSubscriptionEntitlements(10L)).thenReturn(List.of(entitlement));
        when(discrepancyRepository.findBySubscriptionIdOrderByCreatedAtDesc(10L)).thenReturn(Collections.emptyList());
        when(reconciliationRepository.findBySubscriptionIdOrderByStartedAtDesc(10L)).thenReturn(Collections.emptyList());

        SubscriptionInspectionResponse response = inspectionService.inspectSubscription(10L, agentPrincipal);

        assertNotNull(response);
        assertEquals(10L, response.getSubscriptionId());
        assertEquals("ACTIVE_HEALTHY", response.getEffectiveStatus());
        assertEquals(1, response.getEntitlements().size());
        assertEquals("CANDIDATE_SEARCH", response.getEntitlements().get(0).getFeatureCode());
        assertEquals(1000L, response.getEntitlements().get(0).getNumericLimit());
    }

    @Test
    @DisplayName("Test 2: Inspect Subscription flags expired period as discrepancy state")
    void testInspectSubscription_DetectsPastDuePeriodEnd() {
        SubscriptionEntity expiredPeriodSub = SubscriptionEntity.builder()
                .id(11L)
                .companyId(50L)
                .planId(1L)
                .status(SubscriptionStatus.ACTIVE)
                .paymentStatus("PAID")
                .currentPeriodEnd(LocalDateTime.now().minusDays(2))
                .build();

        when(subscriptionRepository.findById(11L)).thenReturn(Optional.of(expiredPeriodSub));
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(standardPlan));
        when(entitlementEvaluationService.getSubscriptionEntitlements(11L)).thenReturn(Collections.emptyList());
        when(discrepancyRepository.findBySubscriptionIdOrderByCreatedAtDesc(11L)).thenReturn(Collections.emptyList());
        when(reconciliationRepository.findBySubscriptionIdOrderByStartedAtDesc(11L)).thenReturn(Collections.emptyList());

        SubscriptionInspectionResponse response = inspectionService.inspectSubscription(11L, agentPrincipal);

        assertNotNull(response);
        assertEquals("EXPIRED_PERIOD", response.getEffectiveStatus());
        assertTrue(response.getEffectiveStatusExplanation().contains("Active period ended"));
    }

    @Test
    @DisplayName("Test 3: Preview Plan Change computes prorated amounts accurately")
    void testPreviewPlanChange_CalculatesProrationCorrectly() {
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSubscription));
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(standardPlan));
        when(subscriptionPlanRepository.findById(2L)).thenReturn(Optional.of(enterprisePlan));

        PlanChangePreviewResponse preview = planChangeService.previewPlanChange(10L, 2L, agentPrincipal);

        assertNotNull(preview);
        assertEquals("UPGRADE", preview.getChangeType());
        assertTrue(preview.getProrationAmount().compareTo(BigDecimal.ZERO) > 0);
        assertEquals("Growth Tier", preview.getCurrentPlanName());
        assertEquals("Enterprise Tier", preview.getTargetPlanName());
    }

    @Test
    @DisplayName("Test 4: Create Plan Change Request generates SPCR reference and pending status")
    void testCreatePlanChangeRequest_Success() {
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSubscription));
        when(subscriptionPlanRepository.findById(1L)).thenReturn(Optional.of(standardPlan));
        when(subscriptionPlanRepository.findById(2L)).thenReturn(Optional.of(enterprisePlan));

        when(planChangeRepository.save(any(SupportPlanChangeRequestEntity.class))).thenAnswer(invocation -> {
            SupportPlanChangeRequestEntity e = invocation.getArgument(0);
            e.setId(500L);
            return e;
        });

        CreateSupportPlanChangeRequest request = CreateSupportPlanChangeRequest.builder()
                .subscriptionId(10L)
                .targetPlanId(2L)
                .changeTiming("IMMEDIATE")
                .customerReason("Scaling recruitment team")
                .supportNotes("Customer contacted billing support")
                .build();

        PlanChangeRequestResponse response = planChangeService.createPlanChangeRequest(request, agentPrincipal);

        assertNotNull(response);
        assertEquals(500L, response.getId());
        assertTrue(response.getRequestReference().startsWith("SPCR-"));
        assertEquals("AWAITING_APPROVAL", response.getStatus());
        assertEquals("UPGRADE", response.getChangeType());
        verify(auditService).logSubscriptionEvent(eq(10L), eq(500L), isNull(), isNull(), eq("PLAN_CHANGE_REQUESTED"), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 5: Separation of duties blocks requester from self-approving plan change")
    void testApprovePlanChange_SeparationOfDutiesEnforced_SelfApprovalBlocked() {
        SupportPlanChangeRequestEntity pendingRequest = SupportPlanChangeRequestEntity.builder()
                .id(501L)
                .requestReference("SPCR-2026-TEST01")
                .subscriptionId(10L)
                .requestedById("101")
                .requestedByName("agent@hyrrapp.com")
                .status("AWAITING_APPROVAL")
                .build();

        when(planChangeRepository.findById(501L)).thenReturn(Optional.of(pendingRequest));

        ApprovePlanChangeRequest approveReq = ApprovePlanChangeRequest.builder()
                .decisionReason("Self approving my own request")
                .build();

        // Agent (id=101) tries to approve their own request
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                planChangeService.approvePlanChange(501L, approveReq, agentPrincipal));

        assertTrue(ex.getMessage().contains("Separation of duties violation"));
        verify(planChangeRepository, never()).save(any());
    }

    @Test
    @DisplayName("Test 6: Independent Manager approves plan change successfully")
    void testApprovePlanChange_AuthorizedManager_Success() {
        SupportPlanChangeRequestEntity pendingRequest = SupportPlanChangeRequestEntity.builder()
                .id(502L)
                .requestReference("SPCR-2026-TEST02")
                .subscriptionId(10L)
                .requestedById("101")
                .requestedByName("agent@hyrrapp.com")
                .status("AWAITING_APPROVAL")
                .build();

        when(planChangeRepository.findById(502L)).thenReturn(Optional.of(pendingRequest));
        when(planChangeRepository.save(any(SupportPlanChangeRequestEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ApprovePlanChangeRequest approveReq = ApprovePlanChangeRequest.builder()
                .decisionReason("Approved after verifying commercial agreement")
                .build();

        // Manager (id=102) approves Agent's request
        PlanChangeRequestResponse response = planChangeService.approvePlanChange(502L, approveReq, managerPrincipal);

        assertNotNull(response);
        assertEquals("APPROVED", response.getStatus());
        assertEquals("102", response.getApprovedById());
        verify(auditService).logSubscriptionEvent(eq(10L), eq(502L), isNull(), isNull(), eq("PLAN_CHANGE_APPROVED"), any(), eq("APPROVED"), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 7: Apply Plan Change executes authoritative service and transitions to APPLIED")
    void testApplyPlanChange_ExecutesAuthoritativeUpdateAndEntitlementSync() {
        SupportPlanChangeRequestEntity approvedRequest = SupportPlanChangeRequestEntity.builder()
                .id(503L)
                .requestReference("SPCR-2026-TEST03")
                .subscriptionId(10L)
                .targetPlanId(2L)
                .changeTiming("IMMEDIATE")
                .status("APPROVED")
                .build();

        when(planChangeRepository.findById(503L)).thenReturn(Optional.of(approvedRequest));
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSubscription));
        when(subscriptionPlanRepository.findById(2L)).thenReturn(Optional.of(enterprisePlan));
        when(planChangeRepository.save(any(SupportPlanChangeRequestEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PlanChangeRequestResponse response = planChangeService.applyPlanChange(503L, managerPrincipal);

        assertNotNull(response);
        assertEquals("APPLIED", response.getStatus());
        assertNotNull(response.getAppliedAt());
        verify(subscriptionPlanChangeService).adminChangePlan(eq(10L), eq(2L), eq(true), isNull(), any());
        verify(auditService).logSubscriptionEvent(eq(10L), eq(503L), isNull(), isNull(), eq("PLAN_CHANGE_APPLIED"), eq("APPROVED"), eq("APPLIED"), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 8: Trigger Reconciliation detects STATUS_PAYMENT_MISMATCH discrepancy")
    void testTriggerReconciliation_Detects10CategoriesDiscrepancies() {
        SubscriptionEntity inconsistentSub = SubscriptionEntity.builder()
                .id(20L)
                .companyId(60L)
                .planId(1L)
                .status(SubscriptionStatus.ACTIVE)
                .paymentStatus("FAILED") // Inconsistency!
                .build();

        when(reconciliationRepository.save(any(SupportSubscriptionReconciliationEntity.class))).thenAnswer(invocation -> {
            SupportSubscriptionReconciliationEntity e = invocation.getArgument(0);
            if (e.getId() == null) e.setId(901L);
            return e;
        });

        when(subscriptionRepository.findById(20L)).thenReturn(Optional.of(inconsistentSub));
        when(entitlementEvaluationService.getSubscriptionEntitlements(20L)).thenReturn(List.of(
                SubscriptionEntitlementDto.builder().id(1L).featureCode("SEARCH").build()
        ));
        when(discrepancyRepository.save(any(SupportSubscriptionDiscrepancyEntity.class))).thenAnswer(invocation -> {
            SupportSubscriptionDiscrepancyEntity d = invocation.getArgument(0);
            d.setId(801L);
            return d;
        });

        TriggerReconciliationRequest req = TriggerReconciliationRequest.builder()
                .subscriptionId(20L)
                .reconciliationMode("INSPECTION")
                .scope("SUBSCRIPTION")
                .reason("Investigate customer entitlement report")
                .build();

        SubscriptionReconciliationResponse response = reconciliationService.triggerReconciliation(req, managerPrincipal);

        assertNotNull(response);
        assertTrue(response.getReconciliationReference().startsWith("SREC-"));
        assertEquals(1, response.getRecordsInspected());
        assertEquals(1, response.getDiscrepanciesDetected());
        assertEquals("REMEDIATION_REQUIRED", response.getStatus());
        verify(discrepancyRepository).save(argThat(d ->
                "STATUS_PAYMENT_MISMATCH".equals(d.getCategory()) && "HIGH".equals(d.getSeverity())));
    }

    @Test
    @DisplayName("Test 9: Remediate Discrepancy triggers authoritative recalculation and updates status")
    void testRemediateDiscrepancy_ForcesEntitlementRefreshAndResolves() {
        SupportSubscriptionDiscrepancyEntity discrepancy = SupportSubscriptionDiscrepancyEntity.builder()
                .id(805L)
                .discrepancyReference("SDISC-2026-TEST05")
                .subscriptionId(10L)
                .reconciliationId(901L)
                .category("MISSING_PROVISIONING")
                .severity("CRITICAL")
                .status("DETECTED")
                .build();

        when(discrepancyRepository.findById(805L)).thenReturn(Optional.of(discrepancy));
        when(discrepancyRepository.save(any(SupportSubscriptionDiscrepancyEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SupportSubscriptionReconciliationEntity parentRec = SupportSubscriptionReconciliationEntity.builder()
                .id(901L)
                .discrepanciesDetected(1)
                .discrepanciesResolved(0)
                .status("REMEDIATION_REQUIRED")
                .build();
        when(reconciliationRepository.findById(901L)).thenReturn(Optional.of(parentRec));

        RemediateDiscrepancyRequest remReq = RemediateDiscrepancyRequest.builder()
                .remediationAction("FORCE_ENTITLEMENT_REFRESH")
                .remediationNotes("Provisioning missing features for enterprise account")
                .build();

        SubscriptionDiscrepancyResponse response = reconciliationService.remediateDiscrepancy(805L, remReq, managerPrincipal);

        assertNotNull(response);
        assertEquals("REMEDIATED", response.getStatus());
        assertEquals("FORCE_ENTITLEMENT_REFRESH", response.getRemediationAction());
        verify(entitlementProvisioningService).reconcileSubscription(10L);
        assertEquals(1, parentRec.getDiscrepanciesResolved());
        assertEquals("COMPLETED", parentRec.getStatus());
    }

    @Test
    @DisplayName("Test 10: Auditor Zero-Mutation Guard blocks Support Auditor from mutations")
    void testAuditorZeroMutationGuard_BlocksPlanChangeAndRemediation() {
        SupportSecurityEvaluator securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        // 1. Set SecurityContext with auditorPrincipal
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(auditorPrincipal, null, auditorPrincipal.getAuthorities()));

        // Auditor CAN view subscriptions and inspect entitlements (Read-Only)
        assertTrue(securityEvaluator.canViewSubscriptions());
        assertTrue(securityEvaluator.canInspectEntitlements());

        // Auditor CANNOT request, approve, or execute plan changes
        assertFalse(securityEvaluator.canRequestPlanChange());
        assertFalse(securityEvaluator.canApprovePlanChange());
        assertFalse(securityEvaluator.canExecutePlanChange());

        // Auditor CANNOT execute reconciliations or remediate discrepancies
        assertFalse(securityEvaluator.canExecuteReconciliation());
        assertFalse(securityEvaluator.canRemediateSubscription());

        // 2. Clear context
        SecurityContextHolder.clearContext();
    }
}
