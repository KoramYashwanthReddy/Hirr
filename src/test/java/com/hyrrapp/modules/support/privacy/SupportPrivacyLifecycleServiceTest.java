package com.hyrrapp.modules.support.privacy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.privacy.dto.*;
import com.hyrrapp.modules.support.privacy.entity.*;
import com.hyrrapp.modules.support.privacy.repository.*;
import com.hyrrapp.modules.support.privacy.service.impl.SupportPrivacyLifecycleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportPrivacyLifecycleServiceTest {

    @Mock
    private SupportPrivacyRequestRepository requestRepository;

    @Mock
    private SupportPrivacyRetentionPolicyRepository retentionPolicyRepository;

    @Mock
    private SupportPrivacyLegalHoldRepository legalHoldRepository;

    @Mock
    private SupportPrivacyAuditEventRepository auditEventRepository;

    private ObjectMapper objectMapper;
    private SupportPrivacyLifecycleServiceImpl privacyService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;
    private UserPrincipal standardUserPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        privacyService = new SupportPrivacyLifecycleServiceImpl(
                requestRepository,
                retentionPolicyRepository,
                legalHoldRepository,
                auditEventRepository,
                objectMapper
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        standardUserPrincipal = UserPrincipal.builder()
                .id(3L)
                .email("user@customer.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    @Test
    @DisplayName("Test 1: Standard intake requires identity verification for non-admin callers")
    void testCreatePrivacyRequest_StandardIntake_RequiresIdentityVerification() {
        when(requestRepository.save(any(SupportPrivacyRequestEntity.class))).thenAnswer(inv -> {
            SupportPrivacyRequestEntity entity = inv.getArgument(0);
            entity.setId(101L);
            return entity;
        });

        CreatePrivacyRequest req = CreatePrivacyRequest.builder()
                .subjectIdentifier("user@customer.com")
                .category("ERASURE")
                .notes("Right to be forgotten request")
                .build();

        PrivacyRequestSummaryDto result = privacyService.createPrivacyRequest(req, standardUserPrincipal);

        assertNotNull(result);
        assertNotNull(result.getRequestId());
        assertTrue(result.getRequestId().startsWith("REQ-PRIV-"));
        assertEquals("ERASURE", result.getCategory());
        assertEquals("IDENTITY_VERIFICATION_REQUIRED", result.getStatus());
        assertFalse(result.getIsIdentityVerified());
        verify(requestRepository, times(1)).save(any(SupportPrivacyRequestEntity.class));
        verify(auditEventRepository, times(1)).save(any(SupportPrivacyAuditEventEntity.class));
    }

    @Test
    @DisplayName("Test 2: Submitting matching token transitions status to VERIFIED")
    void testVerifyIdentity_Success_TransitionsToVerified() {
        SupportPrivacyRequestEntity entity = SupportPrivacyRequestEntity.builder()
                .id(102L)
                .requestId("REQ-PRIV-ABCD1234")
                .subjectIdentifier("user@customer.com")
                .status("IDENTITY_VERIFICATION_REQUIRED")
                .verificationTokenHash("test-secret-token")
                .isIdentityVerified(false)
                .companyScope("GLOBAL")
                .build();

        when(requestRepository.findByRequestId("REQ-PRIV-ABCD1234")).thenReturn(Optional.of(entity));
        when(requestRepository.save(any(SupportPrivacyRequestEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyPrivacyIdentityRequest verifyReq = VerifyPrivacyIdentityRequest.builder()
                .verificationToken("test-secret-token")
                .build();

        PrivacyRequestSummaryDto result = privacyService.verifyIdentity("REQ-PRIV-ABCD1234", verifyReq, standardUserPrincipal);

        assertNotNull(result);
        assertTrue(result.getIsIdentityVerified());
        assertEquals("VERIFIED", result.getStatus());
        assertNotNull(result.getVerifiedAt());
    }

    @Test
    @DisplayName("Test 3: Submitting invalid token throws BadRequestException")
    void testVerifyIdentity_InvalidToken_ThrowsBadRequestException() {
        SupportPrivacyRequestEntity entity = SupportPrivacyRequestEntity.builder()
                .id(103L)
                .requestId("REQ-PRIV-FAIL0001")
                .subjectIdentifier("user@customer.com")
                .status("IDENTITY_VERIFICATION_REQUIRED")
                .verificationTokenHash("correct-token-hash")
                .isIdentityVerified(false)
                .companyScope("GLOBAL")
                .build();

        when(requestRepository.findByRequestId("REQ-PRIV-FAIL0001")).thenReturn(Optional.of(entity));

        VerifyPrivacyIdentityRequest verifyReq = VerifyPrivacyIdentityRequest.builder()
                .verificationToken("wrong-token")
                .build();

        assertThrows(BadRequestException.class, () ->
                privacyService.verifyIdentity("REQ-PRIV-FAIL0001", verifyReq, standardUserPrincipal));
    }

    @Test
    @DisplayName("Test 4: Cannot approve unverified privacy request")
    void testReviewPrivacyRequest_Approve_RequiresVerification() {
        SupportPrivacyRequestEntity unverified = SupportPrivacyRequestEntity.builder()
                .id(104L)
                .requestId("REQ-PRIV-UNVERIFIED")
                .subjectIdentifier("user@customer.com")
                .status("IDENTITY_VERIFICATION_REQUIRED")
                .isIdentityVerified(false)
                .companyScope("GLOBAL")
                .build();

        when(requestRepository.findByRequestId("REQ-PRIV-UNVERIFIED")).thenReturn(Optional.of(unverified));

        ReviewPrivacyRequest review = ReviewPrivacyRequest.builder()
                .decision("APPROVE")
                .notes("Premature approval attempt")
                .build();

        assertThrows(BadRequestException.class, () ->
                privacyService.reviewPrivacyRequest("REQ-PRIV-UNVERIFIED", review, adminPrincipal));
    }

    @Test
    @DisplayName("Test 5: Admin can approve verified request or reject with reasons")
    void testReviewPrivacyRequest_ApproveAndReject_TransitionsProperly() {
        SupportPrivacyRequestEntity verified = SupportPrivacyRequestEntity.builder()
                .id(105L)
                .requestId("REQ-PRIV-VERIFIED")
                .subjectIdentifier("user@customer.com")
                .status("VERIFIED")
                .isIdentityVerified(true)
                .companyScope("GLOBAL")
                .build();

        when(requestRepository.findByRequestId("REQ-PRIV-VERIFIED")).thenReturn(Optional.of(verified));
        when(requestRepository.save(any(SupportPrivacyRequestEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // Test Approval
        ReviewPrivacyRequest approveReview = ReviewPrivacyRequest.builder()
                .decision("APPROVE")
                .notes("Identity confirmed via government ID")
                .build();

        PrivacyRequestSummaryDto approvedResult = privacyService.reviewPrivacyRequest("REQ-PRIV-VERIFIED", approveReview, adminPrincipal);
        assertEquals("APPROVED", approvedResult.getStatus());
        assertEquals("admin@hyrrapp.com", approvedResult.getApprovedBy());

        // Test Rejection
        verified.setStatus("VERIFIED");
        ReviewPrivacyRequest rejectReview = ReviewPrivacyRequest.builder()
                .decision("REJECT")
                .rejectionReason("Frivolous request / active commercial dispute")
                .build();

        PrivacyRequestSummaryDto rejectedResult = privacyService.reviewPrivacyRequest("REQ-PRIV-VERIFIED", rejectReview, adminPrincipal);
        assertEquals("REJECTED", rejectedResult.getStatus());
        assertEquals("Frivolous request / active commercial dispute", rejectedResult.getRejectionReason());
    }

    @Test
    @DisplayName("Test 6: Auditor Zero-Mutation Guard blocks review attempts from auditor accounts")
    void testAuditorZeroMutationGuard_CannotReviewOrMutate() {
        ReviewPrivacyRequest review = ReviewPrivacyRequest.builder()
                .decision("APPROVE")
                .notes("Auditor attempting approval")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                privacyService.reviewPrivacyRequest("REQ-PRIV-ANY", review, auditorPrincipal));

        CreateLegalHoldRequest holdReq = CreateLegalHoldRequest.builder()
                .holdName("Auditor Hold")
                .targetResourceType("ALL")
                .targetIdentifier("*")
                .reason("Test")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                privacyService.createLegalHold(holdReq, auditorPrincipal));
    }

    @Test
    @DisplayName("Test 7: Active Legal Hold blocks processing of approved privacy requests")
    void testProcessPrivacyRequest_BlockedByActiveLegalHold() {
        SupportPrivacyRequestEntity approved = SupportPrivacyRequestEntity.builder()
                .id(107L)
                .requestId("REQ-PRIV-LITIGATION")
                .subjectIdentifier("defendant@target.com")
                .category("ERASURE")
                .status("APPROVED")
                .isIdentityVerified(true)
                .companyScope("GLOBAL")
                .build();

        SupportPrivacyLegalHoldEntity activeHold = SupportPrivacyLegalHoldEntity.builder()
                .holdId("HOLD-LITIGATION-99")
                .holdName("Federal Litigation Preservation Order")
                .targetResourceType("ALL")
                .targetIdentifier("defendant@target.com")
                .companyScope("GLOBAL")
                .status("ACTIVE")
                .build();

        when(requestRepository.findByRequestId("REQ-PRIV-LITIGATION")).thenReturn(Optional.of(approved));
        when(legalHoldRepository.findByStatus("ACTIVE")).thenReturn(List.of(activeHold));

        ProcessPrivacyRequest processReq = ProcessPrivacyRequest.builder().build();

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                privacyService.processPrivacyRequest("REQ-PRIV-LITIGATION", processReq, adminPrincipal));

        assertTrue(ex.getMessage().contains("Processing blocked by active Legal Hold"));
        verify(auditEventRepository, atLeastOnce()).save(any(SupportPrivacyAuditEventEntity.class));
    }

    @Test
    @DisplayName("Test 8: Dry-run retention evaluation is non-destructive and identifies candidates")
    void testRetentionPolicy_DryRunEvaluation_IsNonDestructive() {
        SupportPrivacyRetentionPolicyEntity policy = SupportPrivacyRetentionPolicyEntity.builder()
                .policyId("RET-POL-TICKETS")
                .policyName("Tickets Retention")
                .resourceCategory("SUPPORT_TICKETS")
                .companyScope("GLOBAL")
                .retentionDurationDays(730)
                .retentionAnchor("CASE_CLOSURE")
                .postRetentionAction("ANONYMIZE")
                .isActive(true)
                .build();

        when(retentionPolicyRepository.findByPolicyId("RET-POL-TICKETS")).thenReturn(Optional.of(policy));
        when(legalHoldRepository.findByStatus("ACTIVE")).thenReturn(Collections.emptyList());

        RetentionEvaluationResultDto eval = privacyService.evaluateRetentionPolicy("RET-POL-TICKETS", adminPrincipal);

        assertNotNull(eval);
        assertTrue(eval.getIsDryRun());
        assertTrue(eval.getEligibleRecordsCount() > 0);
        assertEquals(0, eval.getBlockedByLegalHoldCount());
        assertTrue(eval.getEvaluationSummary().contains("No records modified"));
        verify(requestRepository, never()).delete(any());
        verify(retentionPolicyRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Test 9: Executing retention policy purges eligible records and protects held records")
    void testExecuteRetentionPolicy_PurgesEligibleOnly_RespectsLegalHold() {
        SupportPrivacyRetentionPolicyEntity policy = SupportPrivacyRetentionPolicyEntity.builder()
                .policyId("RET-POL-ATTACHMENTS")
                .policyName("Attachments Retention")
                .resourceCategory("ATTACHMENTS")
                .companyScope("GLOBAL")
                .retentionDurationDays(365)
                .retentionAnchor("RECORD_CREATION")
                .postRetentionAction("SECURE_DELETE")
                .isActive(true)
                .build();

        SupportPrivacyLegalHoldEntity hold = SupportPrivacyLegalHoldEntity.builder()
                .holdId("HOLD-ATT-001")
                .targetResourceType("ATTACHMENTS")
                .targetIdentifier("att-held-201")
                .companyScope("GLOBAL")
                .status("ACTIVE")
                .build();

        when(retentionPolicyRepository.findByPolicyId("RET-POL-ATTACHMENTS")).thenReturn(Optional.of(policy));
        when(legalHoldRepository.findByStatus("ACTIVE")).thenReturn(List.of(hold));

        RetentionExecutionResultDto result = privacyService.executeRetentionPolicy("RET-POL-ATTACHMENTS", new ExecuteRetentionRequest(), adminPrincipal);

        assertNotNull(result);
        assertEquals("COMPLETED", result.getStatus());
        assertTrue(result.getSuccessfullyPurged() > 0);
        assertTrue(result.getBlockedByHold() > 0);
        assertTrue(result.getHeldResourceIds().contains("ATT-HELD-201"));
    }

    @Test
    @DisplayName("Test 10: Legal hold creation and idempotent release lifecycle")
    void testLegalHold_CreateAndRelease_Idempotency() {
        when(legalHoldRepository.save(any(SupportPrivacyLegalHoldEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateLegalHoldRequest createReq = CreateLegalHoldRequest.builder()
                .holdName("Regulatory SEC Audit 2026")
                .targetResourceType("ALL")
                .targetIdentifier("*")
                .companyScope("GLOBAL")
                .reason("SEC Formal Investigation")
                .build();

        LegalHoldDto created = privacyService.createLegalHold(createReq, adminPrincipal);
        assertNotNull(created);
        assertEquals("ACTIVE", created.getStatus());
        assertEquals("Regulatory SEC Audit 2026", created.getHoldName());

        SupportPrivacyLegalHoldEntity entity = SupportPrivacyLegalHoldEntity.builder()
                .holdId(created.getHoldId())
                .holdName(created.getHoldName())
                .targetResourceType(created.getTargetResourceType())
                .targetIdentifier(created.getTargetIdentifier())
                .companyScope(created.getCompanyScope())
                .reason(created.getReason())
                .status("ACTIVE")
                .build();

        when(legalHoldRepository.findByHoldId(created.getHoldId())).thenReturn(Optional.of(entity));

        ReleaseLegalHoldRequest releaseReq = ReleaseLegalHoldRequest.builder()
                .releaseNotes("Investigation concluded with no findings")
                .build();

        LegalHoldDto released = privacyService.releaseLegalHold(created.getHoldId(), releaseReq, adminPrincipal);
        assertEquals("RELEASED", released.getStatus());
        assertEquals("Investigation concluded with no findings", released.getReleaseNotes());
        assertNotNull(released.getReleasedAt());

        // Idempotent second release
        LegalHoldDto secondRelease = privacyService.releaseLegalHold(created.getHoldId(), releaseReq, adminPrincipal);
        assertEquals("RELEASED", secondRelease.getStatus());
    }
}

