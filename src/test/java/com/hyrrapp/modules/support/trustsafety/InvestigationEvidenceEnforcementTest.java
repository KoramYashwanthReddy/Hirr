package com.hyrrapp.modules.support.trustsafety;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.service.SuperAdminCompanyService;
import com.hyrrapp.modules.superadmin.service.SuperAdminJobService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.attachment.storage.SupportAttachmentStorageService;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.*;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.*;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.*;
import com.hyrrapp.modules.support.trustsafety.evidence.service.impl.AuthorizedEnforcementServiceImpl;
import com.hyrrapp.modules.support.trustsafety.evidence.service.impl.ConfidentialityAccessServiceImpl;
import com.hyrrapp.modules.support.trustsafety.evidence.service.impl.EvidenceIntegrityServiceImpl;
import com.hyrrapp.modules.support.trustsafety.evidence.service.impl.InvestigationEvidenceServiceImpl;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class InvestigationEvidenceEnforcementTest {

    @Mock
    private TrustSafetyEvidenceItemRepository evidenceItemRepository;

    @Mock
    private TrustSafetyEvidenceIntegrityLogRepository integrityLogRepository;

    @Mock
    private TrustSafetyEvidenceHandlingHistoryRepository historyRepository;

    @Mock
    private TrustSafetyAccessGrantRepository accessGrantRepository;

    @Mock
    private TrustSafetyEnforcementActionRepository enforcementActionRepository;

    @Mock
    private TrustSafetyInvestigationRepository investigationRepository;

    @Mock
    private TrustSafetyAuditService auditService;

    @Mock
    private SupportAuthorizationService authorizationService;

    @Mock
    private ObjectProvider<SupportAttachmentStorageService> storageServiceProvider;

    @Mock
    private ObjectProvider<SuperAdminJobService> jobServiceProvider;

    @Mock
    private ObjectProvider<SuperAdminCompanyService> companyServiceProvider;

    @Mock
    private SuperAdminJobService jobService;

    private SupportSecurityEvaluator securityEvaluator;
    private ConfidentialityAccessServiceImpl accessService;
    private InvestigationEvidenceServiceImpl evidenceService;
    private EvidenceIntegrityServiceImpl integrityService;
    private AuthorizedEnforcementServiceImpl enforcementService;

    private UserPrincipal candidateUser;
    private UserPrincipal specialistUser;
    private UserPrincipal managerUser;
    private UserPrincipal auditorUser;
    private UserPrincipal companyOwnerUser;

    @BeforeEach
    void setUp() {
        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        accessService = new ConfidentialityAccessServiceImpl(
                accessGrantRepository,
                investigationRepository,
                evidenceItemRepository,
                auditService,
                securityEvaluator
        );

        evidenceService = new InvestigationEvidenceServiceImpl(
                evidenceItemRepository,
                historyRepository,
                integrityLogRepository,
                accessGrantRepository,
                enforcementActionRepository,
                investigationRepository,
                auditService,
                securityEvaluator,
                storageServiceProvider,
                accessService
        );

        integrityService = new EvidenceIntegrityServiceImpl(
                evidenceItemRepository,
                integrityLogRepository,
                historyRepository,
                auditService,
                securityEvaluator,
                storageServiceProvider
        );

        enforcementService = new AuthorizedEnforcementServiceImpl(
                enforcementActionRepository,
                investigationRepository,
                auditService,
                securityEvaluator,
                jobServiceProvider,
                companyServiceProvider
        );

        candidateUser = UserPrincipal.builder()
                .id(101L)
                .email("candidate@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();

        specialistUser = UserPrincipal.builder()
                .id(201L)
                .email("spec@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_TRUST_SAFETY_SPECIALIST")))
                .build();

        managerUser = UserPrincipal.builder()
                .id(202L)
                .email("mgr@hyrrapp.internal")
                .authorities(List.of(
                        new SimpleGrantedAuthority("ROLE_TRUST_SAFETY_MANAGER"),
                        new SimpleGrantedAuthority("ROLE_SUPER_ADMIN")
                ))
                .build();

        auditorUser = UserPrincipal.builder()
                .id(203L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        companyOwnerUser = UserPrincipal.builder()
                .id(204L)
                .email("owner@company.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN")))
                .build();
    }

    private void authenticateAs(UserPrincipal principal) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    @Test
    @DisplayName("Test 1: Register Evidence Artifact - Generates SHA-256 Digest & Preserves Provenance")
    void testRegisterEvidenceSuccess() {
        authenticateAs(specialistUser);

        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(evidenceItemRepository.save(any(TrustSafetyEvidenceItemEntity.class))).thenAnswer(i -> {
            TrustSafetyEvidenceItemEntity entity = i.getArgument(0);
            entity.setId(10L);
            entity.setRegisteredAt(LocalDateTime.now());
            return entity;
        });

        RegisterEvidenceRequest request = RegisterEvidenceRequest.builder()
                .evidenceType("COMMUNICATION_RECORD")
                .title("Recruiter wire transfer solicitation transcript")
                .description("Chat transcript showing request for candidate to pay application fees.")
                .sourceType("USER_SUBMITTED")
                .sourceReference("MCR-2026-0001")
                .sensitivityLevel("CONFIDENTIAL")
                .contentBase64("VGhpcyBpcyBhIHNhbXBsZSB0cmFuc2NyaXB0IGV2aWRlbmNl") // "This is a sample transcript evidence"
                .originalFilename("wire_request.txt")
                .build();

        EvidenceItemResponse response = evidenceService.registerEvidence(1L, request, specialistUser);

        assertNotNull(response);
        assertNotNull(response.getEvidenceReference());
        assertTrue(response.getEvidenceReference().startsWith("EVD-"));
        assertEquals("CONFIDENTIAL", response.getSensitivityLevel());
        assertEquals("REGISTERED", response.getStatus());
        assertNotNull(response.getSha256Digest());
        assertEquals(64, response.getSha256Digest().length());

        verify(evidenceItemRepository, times(1)).save(any(TrustSafetyEvidenceItemEntity.class));
        verify(historyRepository, times(1)).save(any(TrustSafetyEvidenceHandlingHistoryEntity.class));
        verify(auditService, times(1)).recordAuditEvent(any(), eq("TSI-2026-0001"), eq("EVIDENCE_REGISTERED"), any(), eq("REGISTERED"), any(), any(), any(), any());
    }

    @Test
    @DisplayName("Test 2: Cryptographic Digest Verification Match Marks Evidence VERIFIED")
    void testVerifyEvidenceIntegrityMatch() {
        authenticateAs(specialistUser);

        String sampleDigest = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";
        TrustSafetyEvidenceItemEntity item = TrustSafetyEvidenceItemEntity.builder()
                .id(1L)
                .evidenceReference("EVD-2026-0001")
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .sha256Digest(sampleDigest)
                .isVerified(false)
                .build();

        when(evidenceItemRepository.findById(1L)).thenReturn(Optional.of(item));
        when(integrityLogRepository.save(any(TrustSafetyEvidenceIntegrityLogEntity.class))).thenAnswer(i -> {
            TrustSafetyEvidenceIntegrityLogEntity log = i.getArgument(0);
            log.setId(100L);
            log.setVerifiedAt(LocalDateTime.now());
            return log;
        });

        IntegrityVerificationResultResponse result = integrityService.verifyEvidenceIntegrity(1L, new VerifyIntegrityRequest("Scheduled check"), specialistUser);

        assertNotNull(result);
        assertTrue(result.getMatched());
        assertEquals("VERIFIED", result.getVerificationStatus());
        assertTrue(item.getIsVerified());
        assertNotNull(item.getLastVerifiedAt());

        verify(historyRepository, times(1)).save(argThat(h -> "INTEGRITY_VERIFIED".equals(h.getActionType())));
    }

    @Test
    @DisplayName("Test 3: Evidence Non-Presumption Invariant - Intake does not convict target")
    void testEvidenceNonPresumptionInvariant() {
        authenticateAs(specialistUser);

        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(2L)
                .investigationReference("TSI-2026-0002")
                .status("OPEN")
                .build();

        when(investigationRepository.findById(2L)).thenReturn(Optional.of(investigation));
        when(evidenceItemRepository.save(any(TrustSafetyEvidenceItemEntity.class))).thenAnswer(i -> {
            TrustSafetyEvidenceItemEntity e = i.getArgument(0);
            e.setId(11L);
            return e;
        });

        RegisterEvidenceRequest request = RegisterEvidenceRequest.builder()
                .evidenceType("COMMUNICATION_RECORD")
                .title("Allegation screenshots")
                .sourceType("USER_SUBMITTED")
                .sensitivityLevel("STANDARD_INTERNAL")
                .contentBase64("c2NyZWVuc2hvdF9kYXRh")
                .build();

        EvidenceItemResponse response = evidenceService.registerEvidence(2L, request, specialistUser);

        assertNotNull(response);
        assertEquals("REGISTERED", response.getStatus());
        // Invariant: investigation remains OPEN, no automatic punishment or finding triggered
        assertEquals("OPEN", investigation.getStatus());
    }

    @Test
    @DisplayName("Test 4: Cross-Tenant Isolation - External candidate cannot view investigation evidence")
    void testCrossTenantIsolationBlocksCandidate() {
        authenticateAs(candidateUser);

        assertThrows(AccessDeniedException.class, () ->
                evidenceService.getEvidenceByInvestigationId(1L, candidateUser)
        );
    }

    @Test
    @DisplayName("Test 5: Cross-Tenant Isolation - Company admin cannot view investigation evidence")
    void testCrossTenantIsolationBlocksCompanyAdmin() {
        authenticateAs(companyOwnerUser);

        assertThrows(AccessDeniedException.class, () ->
                evidenceService.getEvidenceByInvestigationId(1L, companyOwnerUser)
        );
    }

    @Test
    @DisplayName("Test 6: Auditor Zero-Mutation Guard Blocks Auditor Writes")
    void testAuditorZeroMutationGuard() {
        authenticateAs(auditorUser);

        RegisterEvidenceRequest regReq = RegisterEvidenceRequest.builder()
                .evidenceType("OTHER")
                .title("Auditor uploaded evidence")
                .sourceType("USER_SUBMITTED")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                evidenceService.registerEvidence(1L, regReq, auditorUser)
        );

        CreateEnforcementRecommendationRequest enfReq = CreateEnforcementRecommendationRequest.builder()
                .targetType("JOB_POSTING")
                .targetId(8801L)
                .actionType("REMOVE_JOB_POSTING")
                .policyReasonCode("TERMS_VIOLATION")
                .factualRationale("Auditor proposing action")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                enforcementService.createRecommendation(1L, enfReq, auditorUser)
        );
    }

    @Test
    @DisplayName("Test 7: Scoped Time-Bounded Access Grants with Managerial Revocation")
    void testScopedAccessGrantLifecycle() {
        authenticateAs(managerUser);

        TrustSafetyInvestigationEntity investigation = TrustSafetyInvestigationEntity.builder()
                .id(1L)
                .investigationReference("TSI-2026-0001")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(investigation));
        when(accessGrantRepository.save(any(TrustSafetyAccessGrantEntity.class))).thenAnswer(i -> {
            TrustSafetyAccessGrantEntity g = i.getArgument(0);
            g.setId(50L);
            return g;
        });

        CreateAccessGrantRequest req = CreateAccessGrantRequest.builder()
                .grantedToUserId(305L)
                .grantedToEmail("legal.counsel@hyrrapp.internal")
                .permittedOperations("VIEW_METADATA")
                .justification("Legal review for potential corporate liability.")
                .durationHours(48)
                .build();

        AccessGrantResponse grant = accessService.createAccessGrant(1L, req, managerUser);

        assertNotNull(grant);
        assertTrue(grant.getGrantReference().startsWith("GRNT-"));
        assertTrue(grant.getIsActive());

        // Revoke grant
        when(accessGrantRepository.findById(50L)).thenReturn(Optional.of(TrustSafetyAccessGrantEntity.builder()
                .id(50L)
                .grantReference(grant.getGrantReference())
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .grantedToEmail("legal.counsel@hyrrapp.internal")
                .expiresAt(LocalDateTime.now().plusDays(2))
                .isRevoked(false)
                .build()));

        AccessGrantResponse revoked = accessService.revokeAccessGrant(50L, new RevokeAccessGrantRequest("Review concluded"), managerUser);
        assertNotNull(revoked);
        assertTrue(revoked.getIsRevoked());
        assertFalse(revoked.getIsActive());
    }

    @Test
    @DisplayName("Test 8: Self-Grant Prevention Invariant - Actor cannot grant themselves access")
    void testSelfGrantPrevention() {
        authenticateAs(managerUser); // User 202

        CreateAccessGrantRequest req = CreateAccessGrantRequest.builder()
                .grantedToUserId(202L) // Self-grant attempt
                .grantedToEmail("mgr@hyrrapp.internal")
                .justification("Self grant")
                .build();

        when(investigationRepository.findById(1L)).thenReturn(Optional.of(TrustSafetyInvestigationEntity.builder().id(1L).build()));

        assertThrows(AccessDeniedException.class, () ->
                accessService.createAccessGrant(1L, req, managerUser)
        );
    }

    @Test
    @DisplayName("Test 9: Separation of Duties - Requester cannot self-approve enforcement recommendation")
    void testEnforcementSeparationOfDuties() {
        authenticateAs(specialistUser); // User 201

        TrustSafetyEnforcementActionEntity action = TrustSafetyEnforcementActionEntity.builder()
                .id(1L)
                .enforcementReference("ENF-2026-0001")
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .actionType("REMOVE_JOB_POSTING")
                .status("PENDING_APPROVAL")
                .requestedById("201") // Specialist 201 requested
                .requestedByName("Alex Vance")
                .build();

        when(enforcementActionRepository.findById(1L)).thenReturn(Optional.of(action));

        ReviewEnforcementRecommendationRequest reviewReq = ReviewEnforcementRecommendationRequest.builder()
                .approved(true)
                .decisionReason("Self review attempt")
                .build();

        // Specialist 201 attempts self-approval -> blocked!
        assertThrows(AccessDeniedException.class, () ->
                enforcementService.reviewRecommendation(1L, reviewReq, specialistUser)
        );

        // Manager 202 (independent reviewer) reviews recommendation -> allowed!
        authenticateAs(managerUser);
        when(enforcementActionRepository.save(any(TrustSafetyEnforcementActionEntity.class))).thenAnswer(i -> i.getArgument(0));

        EnforcementActionResponse approved = enforcementService.reviewRecommendation(1L, reviewReq, managerUser);
        assertNotNull(approved);
        assertEquals("APPROVED", approved.getStatus());
        assertEquals("202", approved.getReviewedById());
    }

    @Test
    @DisplayName("Test 10: Authorized Enforcement Execution - Idempotency & Downstream Service Dispatch")
    void testAuthorizedEnforcementExecutionIdempotent() {
        authenticateAs(managerUser);

        TrustSafetyEnforcementActionEntity approvedAction = TrustSafetyEnforcementActionEntity.builder()
                .id(2L)
                .enforcementReference("ENF-2026-0002")
                .investigationId(1L)
                .investigationReference("TSI-2026-0001")
                .targetType("JOB_POSTING")
                .targetId(8801L)
                .actionType("REMOVE_JOB_POSTING")
                .status("APPROVED")
                .executionAttempts(0)
                .build();

        when(enforcementActionRepository.findById(2L)).thenReturn(Optional.of(approvedAction));
        when(enforcementActionRepository.save(any(TrustSafetyEnforcementActionEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(jobServiceProvider.getIfAvailable()).thenReturn(jobService);

        ExecuteEnforcementActionRequest execReq = ExecuteEnforcementActionRequest.builder()
                .idempotencyKey("IDEM-TEST-8801-EXEC")
                .build();

        EnforcementActionResponse result = enforcementService.executeAction(2L, execReq, managerUser);

        assertNotNull(result);
        assertEquals("EXECUTED", result.getStatus());
        assertEquals("SUCCESS", result.getExecutionOutcome());
        verify(jobService, times(1)).deleteJob(eq(8801L), anyString());

        // Repeat execution with same key -> returns existing without re-executing jobService
        EnforcementActionResponse secondResult = enforcementService.executeAction(2L, execReq, managerUser);
        assertEquals("EXECUTED", secondResult.getStatus());
        verify(jobService, times(1)).deleteJob(eq(8801L), anyString()); // Still 1 call, idempotent!
    }
}

