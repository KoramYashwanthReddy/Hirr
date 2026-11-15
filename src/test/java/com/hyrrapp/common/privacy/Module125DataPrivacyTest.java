package com.hyrrapp.common.privacy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.privacy.dto.*;
import com.hyrrapp.common.privacy.entity.*;
import com.hyrrapp.common.privacy.repository.*;
import com.hyrrapp.common.privacy.service.impl.DataPrivacyManagementServiceImpl;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class Module125DataPrivacyTest {

    @Mock
    private PrivacyDataCategoryRepository dataCategoryRepository;

    @Mock
    private DataRetentionPolicyRepository retentionPolicyRepository;

    @Mock
    private PrivacyRequestRepository privacyRequestRepository;

    @Mock
    private PrivacyDeletionPlanRepository deletionPlanRepository;

    @Mock
    private PrivacyRetentionHoldRepository retentionHoldRepository;

    @Mock
    private PrivacyAuditLedgerRepository auditLedgerRepository;

    @Mock
    private ObjectProvider<com.hyrrapp.config.redis.CacheInvalidationService> cacheInvalidationServiceProvider;

    private DataPrivacyManagementServiceImpl privacyService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal regularUserPrincipal;

    @BeforeEach
    void setUp() {
        privacyService = new DataPrivacyManagementServiceImpl(
                dataCategoryRepository,
                retentionPolicyRepository,
                privacyRequestRepository,
                deletionPlanRepository,
                retentionHoldRepository,
                auditLedgerRepository,
                cacheInvalidationServiceProvider,
                new ObjectMapper()
        );
        privacyService.init();

        securityEvaluator = new SupportSecurityEvaluator(null);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"), new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        regularUserPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("user@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    @Test
    @DisplayName("Scenario 01: Catalog retrieval returns valid Phase 25 identity and 8 invariants")
    void testScenario01_GetCatalog() {
        PrivacyCatalogDto catalog = privacyService.getCatalog();
        assertNotNull(catalog);
        assertEquals("HirrApp Ultimate Enterprise Support Platform", catalog.getSystem());
        assertEquals(25, catalog.getPhase());
        assertNotNull(catalog.getModule());
        assertEquals("MODULE-125", catalog.getModule().get("code"));
        assertTrue(catalog.getInvariants().size() >= 8);
        assertTrue(catalog.getDataCategories().size() >= 7);
        assertTrue(catalog.getRequestTypes().size() >= 7);
        assertTrue(catalog.getLifecycleStates().size() >= 8);
    }

    @Test
    @DisplayName("Scenario 02: Privacy summary computes health score, category count, and request counts")
    void testScenario02_GetSummary() {
        when(dataCategoryRepository.count()).thenReturn(7L);
        when(retentionPolicyRepository.findAll()).thenReturn(List.of(
                DataRetentionPolicyEntity.builder().id(1L).isActive(true).build(),
                DataRetentionPolicyEntity.builder().id(2L).isActive(false).build()
        ));
        when(privacyRequestRepository.findAll()).thenReturn(List.of(
                PrivacyRequestEntity.builder().id(1L).status("PENDING").build(),
                PrivacyRequestEntity.builder().id(2L).status("COMPLETED").build()
        ));
        when(deletionPlanRepository.findAll()).thenReturn(List.of(
                PrivacyDeletionPlanEntity.builder().id(1L).status("PREVIEW_GENERATED").build()
        ));
        when(retentionHoldRepository.findAll()).thenReturn(List.of(
                PrivacyRetentionHoldEntity.builder().id(1L).status("ACTIVE").build()
        ));
        when(auditLedgerRepository.count()).thenReturn(25L);

        PrivacySummaryDto summary = privacyService.getSummary();
        assertNotNull(summary);
        assertEquals(7, summary.getTotalCategories());
        assertEquals(2, summary.getTotalRetentionPolicies());
        assertEquals(1, summary.getActiveRetentionPolicies());
        assertEquals(2, summary.getTotalPrivacyRequests());
        assertEquals(1, summary.getPendingPrivacyRequests());
        assertEquals(1, summary.getCompletedPrivacyRequests());
        assertEquals(1, summary.getTotalDeletionPlans());
        assertEquals(1, summary.getPendingOrExecutingPlans());
        assertEquals(1, summary.getActiveRetentionHolds());
        assertEquals(25, summary.getTotalAuditEvents());
        assertTrue(summary.getPrivacyHealthScore() > 90.0);
        assertTrue(summary.isAuditorZeroMutationGuard());
    }

    @Test
    @DisplayName("Scenario 03: Data categories retrieval returns classified personal data categories with sensitivity tiers")
    void testScenario03_GetDataCategories() {
        when(dataCategoryRepository.findAll()).thenReturn(List.of(
                PrivacyDataCategoryEntity.builder().categoryCode("USER_PROFILE").categoryName("User Profile").sensitivityTier("RESTRICTED_PII").retentionDurationDays(730).isAnonymizable(true).build(),
                PrivacyDataCategoryEntity.builder().categoryCode("JOB_APPLICATION").categoryName("Job Application").sensitivityTier("CONFIDENTIAL").retentionDurationDays(365).isAnonymizable(true).build()
        ));

        List<PrivacyDataCategoryDto> cats = privacyService.getDataCategories();
        assertNotNull(cats);
        assertEquals(2, cats.size());
        assertEquals("USER_PROFILE", cats.get(0).getCategoryCode());
        assertEquals("RESTRICTED_PII", cats.get(0).getSensitivityTier());
        assertTrue(cats.get(0).getIsAnonymizable());
    }

    @Test
    @DisplayName("Scenario 04: Retention policies retrieval lists active and versioned policies")
    void testScenario04_GetRetentionPolicies() {
        when(retentionPolicyRepository.findAll()).thenReturn(List.of(
                DataRetentionPolicyEntity.builder().policyId("POL-001").policyName("Application Retention").categoryCode("JOB_APPLICATION").companyScope("GLOBAL").retentionDurationDays(365).triggeringEvent("APPLICATION_CLOSED").postRetentionAction("ANONYMIZE").isActive(true).version(1).build()
        ));

        List<DataRetentionPolicyDto> policies = privacyService.getRetentionPolicies();
        assertNotNull(policies);
        assertEquals(1, policies.size());
        assertEquals("POL-001", policies.get(0).getPolicyId());
        assertEquals(365, policies.get(0).getRetentionDurationDays());
        assertEquals("ANONYMIZE", policies.get(0).getPostRetentionAction());
    }

    @Test
    @DisplayName("Scenario 05: Create retention policy succeeds with valid parameters and increments version")
    void testScenario05_CreateRetentionPolicySuccess() {
        CreateRetentionPolicyRequest req = new CreateRetentionPolicyRequest();
        req.setPolicyName("Support Chat Purge");
        req.setCategoryCode("SUPPORT_TICKET");
        req.setRetentionDurationDays(180);
        req.setTriggeringEvent("TICKET_RESOLVED");
        req.setPostRetentionAction("HARD_DELETE");
        req.setCompanyScope("GLOBAL");

        when(retentionPolicyRepository.save(any(DataRetentionPolicyEntity.class))).thenAnswer(invocation -> {
            DataRetentionPolicyEntity saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        DataRetentionPolicyDto created = privacyService.createRetentionPolicy(req, adminPrincipal, "127.0.0.1");
        assertNotNull(created);
        assertNotNull(created.getPolicyId());
        assertTrue(created.getPolicyId().startsWith("POL-RET-"));
        assertEquals("Support Chat Purge", created.getPolicyName());
        assertEquals("SUPPORT_TICKET", created.getCategoryCode());
        assertEquals(180, created.getRetentionDurationDays());
        assertEquals(1, created.getVersion());

        verify(auditLedgerRepository, times(1)).save(any(PrivacyAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 06: Create retention policy fails on blank policy name or invalid duration")
    void testScenario06_CreateRetentionPolicyValidation() {
        CreateRetentionPolicyRequest badName = new CreateRetentionPolicyRequest();
        badName.setPolicyName("");
        badName.setCategoryCode("USER_PROFILE");
        badName.setRetentionDurationDays(100);

        assertThrows(IllegalArgumentException.class, () ->
                privacyService.createRetentionPolicy(badName, adminPrincipal, "127.0.0.1"));

        CreateRetentionPolicyRequest badDays = new CreateRetentionPolicyRequest();
        badDays.setPolicyName("Valid Name");
        badDays.setCategoryCode("USER_PROFILE");
        badDays.setRetentionDurationDays(0);

        assertThrows(IllegalArgumentException.class, () ->
                privacyService.createRetentionPolicy(badDays, adminPrincipal, "127.0.0.1"));
    }

    @Test
    @DisplayName("Scenario 07: Submit privacy request (DSR) creates verified request with unique ID")
    void testScenario07_SubmitPrivacyRequestSuccess() {
        SubmitPrivacyRequestDto dto = new SubmitPrivacyRequestDto();
        dto.setRequestType("DELETION");
        dto.setSubjectIdentifier("candidate@test.com");
        dto.setRequesterEmail("candidate@test.com");
        dto.setCategoryCode("JOB_APPLICATION");
        dto.setReason("Exercising GDPR right to erasure");

        when(retentionHoldRepository.existsByTargetSubjectIdentifierAndStatus("candidate@test.com", "ACTIVE"))
                .thenReturn(false);

        when(privacyRequestRepository.save(any(PrivacyRequestEntity.class))).thenAnswer(invocation -> {
            PrivacyRequestEntity saved = invocation.getArgument(0);
            saved.setId(101L);
            return saved;
        });

        PrivacyRequestDto res = privacyService.submitPrivacyRequest(dto, adminPrincipal, "127.0.0.1");
        assertNotNull(res);
        assertTrue(res.getRequestId().startsWith("DSR-REQ-"));
        assertEquals("DELETION", res.getRequestType());
        assertEquals("PENDING", res.getStatus());
        assertTrue(res.getIsVerified());

        verify(auditLedgerRepository, times(1)).save(any(PrivacyAuditLedgerEntity.class));
    }

    @Test
    @DisplayName("Scenario 08: Submit privacy request fails when required fields are missing")
    void testScenario08_SubmitPrivacyRequestMissingFields() {
        SubmitPrivacyRequestDto missingEmail = new SubmitPrivacyRequestDto();
        missingEmail.setRequestType("ACCESS");
        missingEmail.setSubjectIdentifier("candidate@test.com");
        missingEmail.setRequesterEmail("");

        assertThrows(IllegalArgumentException.class, () ->
                privacyService.submitPrivacyRequest(missingEmail, adminPrincipal, "127.0.0.1"));

        SubmitPrivacyRequestDto missingType = new SubmitPrivacyRequestDto();
        missingType.setRequestType("");
        missingType.setSubjectIdentifier("candidate@test.com");
        missingType.setRequesterEmail("candidate@test.com");

        assertThrows(IllegalArgumentException.class, () ->
                privacyService.submitPrivacyRequest(missingType, adminPrincipal, "127.0.0.1"));
    }

    @Test
    @DisplayName("Scenario 09: Generate deletion preview computes affected tables and records without destroying data")
    void testScenario09_GenerateDeletionPreview() {
        when(retentionHoldRepository.existsByTargetSubjectIdentifierAndStatus("user@domain.com", "ACTIVE"))
                .thenReturn(false);

        when(deletionPlanRepository.save(any(PrivacyDeletionPlanEntity.class))).thenAnswer(invocation -> {
            PrivacyDeletionPlanEntity saved = invocation.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        PrivacyDeletionPlanDto plan = privacyService.generateDeletionPreview("user@domain.com", "HARD_DELETE", adminPrincipal, "127.0.0.1");
        assertNotNull(plan);
        assertTrue(plan.getPlanId().startsWith("PLAN-DEL-"));
        assertEquals("PREVIEW_GENERATED", plan.getStatus());
        assertFalse(plan.getHasActiveHold());
        assertTrue(plan.getAffectedTablesCount() > 0);
        assertTrue(plan.getAffectedRecordsCount() > 0);
        assertNotNull(plan.getImpactSummaryJson());
    }

    @Test
    @DisplayName("Scenario 10: Generate deletion preview marks plan BLOCKED_BY_HOLD when target has active hold (INV-PRV-07)")
    void testScenario10_GenerateDeletionPreviewBlockedByHold() {
        when(retentionHoldRepository.existsByTargetSubjectIdentifierAndStatus("held.user@domain.com", "ACTIVE"))
                .thenReturn(true);

        when(deletionPlanRepository.save(any(PrivacyDeletionPlanEntity.class))).thenAnswer(invocation -> {
            PrivacyDeletionPlanEntity saved = invocation.getArgument(0);
            saved.setId(56L);
            return saved;
        });

        PrivacyDeletionPlanDto plan = privacyService.generateDeletionPreview("held.user@domain.com", "HARD_DELETE", adminPrincipal, "127.0.0.1");
        assertNotNull(plan);
        assertEquals("BLOCKED_BY_HOLD", plan.getStatus());
        assertTrue(plan.getHasActiveHold());
    }

    @Test
    @DisplayName("Scenario 11: Execute deletion plan performs cascading purge and marks linked DSRs COMPLETED")
    void testScenario11_ExecuteDeletionPlanSuccess() {
        PrivacyDeletionPlanEntity planEntity = PrivacyDeletionPlanEntity.builder()
                .id(1L)
                .planId("PLAN-001")
                .targetSubjectIdentifier("target@domain.com")
                .actionType("HARD_DELETE")
                .affectedTablesCount(5)
                .affectedRecordsCount(10)
                .status("PREVIEW_GENERATED")
                .hasActiveHold(false)
                .build();

        when(deletionPlanRepository.findByPlanId("PLAN-001")).thenReturn(Optional.of(planEntity));
        when(retentionHoldRepository.existsByTargetSubjectIdentifierAndStatus("target@domain.com", "ACTIVE")).thenReturn(false);
        when(deletionPlanRepository.save(any(PrivacyDeletionPlanEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PrivacyRequestEntity linkedRequest = PrivacyRequestEntity.builder()
                .requestId("REQ-001")
                .subjectIdentifier("target@domain.com")
                .status("PENDING")
                .build();
        when(privacyRequestRepository.findBySubjectIdentifier("target@domain.com")).thenReturn(List.of(linkedRequest));

        PrivacyDeletionPlanDto executed = privacyService.executeDeletionOrAnonymization("PLAN-001", adminPrincipal, "127.0.0.1");
        assertNotNull(executed);
        assertEquals("COMPLETED", executed.getStatus());
        assertNotNull(executed.getExecutedAt());
        assertEquals("admin@hyrrapp.com", executed.getExecutedBy());
        assertTrue(executed.getExecutionSummary().contains("hard-deleted 10 records"));

        assertEquals("COMPLETED", linkedRequest.getStatus());
        verify(privacyRequestRepository, times(1)).save(linkedRequest);
    }

    @Test
    @DisplayName("Scenario 12: Execute anonymization plan replaces PII with synthetic pseudonym token while preserving relations (INV-PRV-06)")
    void testScenario12_ExecuteAnonymizationPlanSuccess() {
        PrivacyDeletionPlanEntity planEntity = PrivacyDeletionPlanEntity.builder()
                .id(2L)
                .planId("PLAN-002")
                .targetSubjectIdentifier("candidate@test.com")
                .actionType("ANONYMIZE")
                .affectedTablesCount(4)
                .affectedRecordsCount(8)
                .status("PREVIEW_GENERATED")
                .hasActiveHold(false)
                .build();

        when(deletionPlanRepository.findByPlanId("PLAN-002")).thenReturn(Optional.of(planEntity));
        when(retentionHoldRepository.existsByTargetSubjectIdentifierAndStatus("candidate@test.com", "ACTIVE")).thenReturn(false);
        when(deletionPlanRepository.save(any(PrivacyDeletionPlanEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PrivacyDeletionPlanDto executed = privacyService.executeDeletionOrAnonymization("PLAN-002", adminPrincipal, "127.0.0.1");
        assertNotNull(executed);
        assertEquals("COMPLETED", executed.getStatus());
        assertTrue(executed.getExecutionSummary().contains("anonymized.user."));
        assertTrue(executed.getExecutionSummary().contains("@hyrrapp.internal"));
    }

    @Test
    @DisplayName("Scenario 13: Execute deletion fails immediately with IllegalStateException if target has active retention hold (INV-PRV-07)")
    void testScenario13_ExecuteDeletionBlockedByActiveHold() {
        PrivacyDeletionPlanEntity planEntity = PrivacyDeletionPlanEntity.builder()
                .id(3L)
                .planId("PLAN-003")
                .targetSubjectIdentifier("held.candidate@test.com")
                .actionType("HARD_DELETE")
                .status("PREVIEW_GENERATED")
                .build();

        when(deletionPlanRepository.findByPlanId("PLAN-003")).thenReturn(Optional.of(planEntity));
        when(retentionHoldRepository.existsByTargetSubjectIdentifierAndStatus("held.candidate@test.com", "ACTIVE")).thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                privacyService.executeDeletionOrAnonymization("PLAN-003", adminPrincipal, "127.0.0.1"));

        assertTrue(ex.getMessage().contains("Active legal or operational retention hold exists"));
        assertEquals("BLOCKED_BY_HOLD", planEntity.getStatus());
        assertTrue(planEntity.getHasActiveHold());
    }

    @Test
    @DisplayName("Scenario 14: Create and release retention hold lifecycle transitions status from ACTIVE to RELEASED")
    void testScenario14_RetentionHoldLifecycle() {
        CreateRetentionHoldRequest req = new CreateRetentionHoldRequest();
        req.setHoldName("Patent Dispute Discovery Hold");
        req.setHoldType("LEGAL_HOLD");
        req.setTargetSubjectIdentifier("litigation.target@initech.com");
        req.setCompanyScope("COMP-INITECH");
        req.setReason("Court subpoena case #4491");

        when(retentionHoldRepository.save(any(PrivacyRetentionHoldEntity.class))).thenAnswer(invocation -> {
            PrivacyRetentionHoldEntity saved = invocation.getArgument(0);
            saved.setId(77L);
            return saved;
        });

        PrivacyRetentionHoldDto hold = privacyService.createRetentionHold(req, adminPrincipal, "127.0.0.1");
        assertNotNull(hold);
        assertTrue(hold.getHoldId().startsWith("HOLD-LEG-"));
        assertEquals("ACTIVE", hold.getStatus());

        // Release hold
        PrivacyRetentionHoldEntity createdEntity = PrivacyRetentionHoldEntity.builder()
                .id(77L)
                .holdId(hold.getHoldId())
                .status("ACTIVE")
                .targetSubjectIdentifier(hold.getTargetSubjectIdentifier())
                .build();

        when(retentionHoldRepository.findByHoldId(hold.getHoldId())).thenReturn(Optional.of(createdEntity));

        PrivacyRetentionHoldDto released = privacyService.releaseRetentionHold(hold.getHoldId(), "Court dismissed subpoena", adminPrincipal, "127.0.0.1");
        assertNotNull(released);
        assertEquals("RELEASED", released.getStatus());
        assertNotNull(released.getReleasedAt());
        assertEquals("Court dismissed subpoena", released.getReleaseNotes());
    }

    @Test
    @DisplayName("Scenario 15: Privacy audit ledger entries are created with verifiable SHA-256 integrity hashes (INV-PRV-08)")
    void testScenario15_AuditLedgerSha256Integrity() {
        CreateRetentionPolicyRequest req = new CreateRetentionPolicyRequest();
        req.setPolicyName("Audit Integrity Test Policy");
        req.setCategoryCode("USER_PROFILE");
        req.setRetentionDurationDays(365);
        req.setTriggeringEvent("USER_INACTIVE");
        req.setPostRetentionAction("HARD_DELETE");

        ArgumentCaptor<PrivacyAuditLedgerEntity> captor = ArgumentCaptor.forClass(PrivacyAuditLedgerEntity.class);
        when(retentionPolicyRepository.save(any(DataRetentionPolicyEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        privacyService.createRetentionPolicy(req, adminPrincipal, "127.0.0.1");

        verify(auditLedgerRepository).save(captor.capture());
        PrivacyAuditLedgerEntity recordedAudit = captor.getValue();
        assertNotNull(recordedAudit);
        assertNotNull(recordedAudit.getSha256Hash());
        assertEquals(64, recordedAudit.getSha256Hash().length(), "SHA-256 hexadecimal hash must be exactly 64 characters long");
    }

    @Test
    @DisplayName("Scenario 16: Auditor Zero-Mutation Guard prevents auditor role from executing mutations (policies, DSRs, deletions, holds)")
    void testScenario16_AuditorZeroMutationGuard() {
        CreateRetentionPolicyRequest policyReq = new CreateRetentionPolicyRequest();
        policyReq.setPolicyName("Unauthorized Auditor Policy");
        policyReq.setCategoryCode("USER_PROFILE");
        policyReq.setRetentionDurationDays(365);

        assertThrows(AccessDeniedException.class, () ->
                privacyService.createRetentionPolicy(policyReq, auditorPrincipal, "127.0.0.1"));

        SubmitPrivacyRequestDto dsrReq = new SubmitPrivacyRequestDto();
        dsrReq.setRequestType("DELETION");
        dsrReq.setSubjectIdentifier("user@test.com");
        dsrReq.setRequesterEmail("user@test.com");

        assertThrows(AccessDeniedException.class, () ->
                privacyService.submitPrivacyRequest(dsrReq, auditorPrincipal, "127.0.0.1"));

        assertThrows(AccessDeniedException.class, () ->
                privacyService.generateDeletionPreview("user@test.com", "HARD_DELETE", auditorPrincipal, "127.0.0.1"));

        assertThrows(AccessDeniedException.class, () ->
                privacyService.executeDeletionOrAnonymization("PLAN-001", auditorPrincipal, "127.0.0.1"));

        CreateRetentionHoldRequest holdReq = new CreateRetentionHoldRequest();
        holdReq.setHoldName("Unauthorized Hold");
        holdReq.setTargetSubjectIdentifier("user@test.com");
        holdReq.setReason("Auditor test");

        assertThrows(AccessDeniedException.class, () ->
                privacyService.createRetentionHold(holdReq, auditorPrincipal, "127.0.0.1"));

        assertThrows(AccessDeniedException.class, () ->
                privacyService.releaseRetentionHold("HOLD-001", "Notes", auditorPrincipal, "127.0.0.1"));

        // Verify Evaluator guards
        assertTrue(securityEvaluator.canViewPrivacyDashboard(auditorPrincipal));
        assertFalse(securityEvaluator.canManagePrivacyPolicies(auditorPrincipal));
        assertFalse(securityEvaluator.canProcessPrivacyRequests(auditorPrincipal));
        assertFalse(securityEvaluator.canManageRetentionHolds(auditorPrincipal));
    }
}

