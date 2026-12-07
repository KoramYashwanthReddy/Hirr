package com.hyrrapp.modules.referral.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.ReferralIdentityEvaluationEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.ReferralIdentityEvaluationRepository;
import com.hyrrapp.modules.referral.repository.ReferralIdentityFindingRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.impl.ReferralIdentityRelationshipServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 20: Self-Referral Detection & Identity Relationship Service Tests")
class ReferralIdentityRelationshipServiceTest {

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralIdentityEvaluationRepository identityEvaluationRepository;

    @Mock
    private ReferralIdentityFindingRepository identityFindingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ReferralRiskAssessmentService riskAssessmentService;

    @Mock
    private ReferralAuditService auditService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralIdentityRelationshipServiceImpl identityService;

    private UserPrincipal recruiterPrincipal;
    private User referrerUser;
    private User candidateUser;
    private ReferralSubmissionEntity standardSubmission;

    @BeforeEach
    void setUp() {
        recruiterPrincipal = UserPrincipal.builder()
                .id(100L)
                .email("recruiter@company.com")
                .firstName("Recruiter")
                .lastName("One")
                .role(Role.COMPANY_ADMIN)
                .enabled(true)
                .build();

        referrerUser = User.builder()
                .id(500L)
                .email("referrer@example.com")
                .phone("+15551234567")
                .twoFactorEnabled(true)
                .build();

        candidateUser = User.builder()
                .id(600L)
                .email("candidate@example.com")
                .phone("+15559876543")
                .twoFactorEnabled(false)
                .build();

        standardSubmission = ReferralSubmissionEntity.builder()
                .id(50L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(600L)
                .candidateEmail("candidate@example.com")
                .candidatePhone("+15559876543")
                .submissionStatus(ReferralStatus.SUBMITTED)
                .build();

        lenient().when(authorizationService.hasCompanyPermission(any(), any(), any())).thenReturn(true);
    }

    @Test
    @DisplayName("Should detect direct self-referral: identical user account ID, confirmed match, review required")
    void shouldDetectDirectSelfReferralSameAccount() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);

        // Candidate user is same as referrer user
        ReferralSubmissionEntity selfSubmission = ReferralSubmissionEntity.builder()
                .id(51L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(500L)
                .candidateEmail("referrer@example.com")
                .build();

        when(referralSubmissionRepository.findById(51L)).thenReturn(Optional.of(selfSubmission));
        when(userRepository.findById(500L)).thenReturn(Optional.of(referrerUser));
        when(identityEvaluationRepository.save(any(ReferralIdentityEvaluationEntity.class)))
                .thenAnswer(inv -> {
                    ReferralIdentityEvaluationEntity e = inv.getArgument(0);
                    e.setId(1L);
                    return e;
                });

        ReferralIdentityEvaluationDto result = identityService.evaluateIdentityRelationship(authentication, 10L, 51L, null);

        assertThat(result).isNotNull();
        assertThat(result.getPrimaryRelationship()).isEqualTo(IdentityRelationshipType.SAME_VERIFIED_ACCOUNT);
        assertThat(result.getIsSelfReferral()).isTrue();
        assertThat(result.getRequiresHumanReview()).isTrue();
        assertThat(result.getEvaluationStatus()).isEqualTo(IdentityEvaluationStatus.COMPLETED);
        assertThat(result.getFindings()).hasSize(2);
        assertThat(result.getFindings().getFirst().getReasonCode()).isEqualTo("DIRECT_SELF_REFERRAL_ACCOUNT");
        assertThat(result.getFindings().getFirst().getVerificationStatus()).isEqualTo(EvidenceVerificationStatus.VERIFIED);
        assertThat(result.getFindings().getFirst().getMatchConfidence()).isEqualTo(IdentityMatchConfidence.CONFIRMED);

        verify(auditService).recordEvent(
                eq(authentication),
                eq(ReferralAuditEventType.REFERRAL_IDENTITY_EVALUATED),
                eq("REFERRAL_IDENTITY_EVALUATION"),
                eq(1L),
                eq(51L),
                isNull(),
                eq(10L),
                eq(ReferralAuditOutcome.SUCCESS),
                anyString(),
                isNull(),
                anyMap(),
                isNull(),
                isNull(),
                eq("ReferralIdentityRelationshipService"),
                anyMap()
        );
    }

    @Test
    @DisplayName("Should detect self-referral via verified email collision: different user ID, same email")
    void shouldDetectSelfReferralViaVerifiedEmail() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);

        // Separate user ID, but matching email
        User distinctUserWithSameEmail = User.builder()
                .id(700L)
                .email("referrer@example.com") // Same as referrerUser
                .phone("+15550000000")
                .build();

        ReferralSubmissionEntity emailCollisionSubmission = ReferralSubmissionEntity.builder()
                .id(52L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(700L)
                .candidateEmail("referrer@example.com")
                .build();

        when(referralSubmissionRepository.findById(52L)).thenReturn(Optional.of(emailCollisionSubmission));
        when(userRepository.findById(500L)).thenReturn(Optional.of(referrerUser));
        when(userRepository.findById(700L)).thenReturn(Optional.of(distinctUserWithSameEmail));
        when(identityEvaluationRepository.save(any(ReferralIdentityEvaluationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralIdentityEvaluationDto result = identityService.evaluateIdentityRelationship(authentication, 10L, 52L, null);

        assertThat(result.getPrimaryRelationship()).isEqualTo(IdentityRelationshipType.SAME_VERIFIED_EMAIL);
        assertThat(result.getIsSelfReferral()).isTrue();
        assertThat(result.getRequiresHumanReview()).isTrue();
        assertThat(result.getFindings()).hasSize(1);
        assertThat(result.getFindings().getFirst().getReasonCode()).isEqualTo("SHARED_VERIFIED_EMAIL");
    }

    @Test
    @DisplayName("Should detect phone overlap: investigation signal requiring review without automated fraud conclusion")
    void shouldDetectPhoneOverlapSignal() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);

        // Referrer phone = +15551234567, Candidate has same phone but different email
        User candidateWithSamePhone = User.builder()
                .id(800L)
                .email("distinct.candidate@example.com")
                .phone("+15551234567")
                .twoFactorEnabled(false)
                .build();

        ReferralSubmissionEntity phoneSubmission = ReferralSubmissionEntity.builder()
                .id(53L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(800L)
                .candidateEmail("distinct.candidate@example.com")
                .candidatePhone("+15551234567")
                .build();

        when(referralSubmissionRepository.findById(53L)).thenReturn(Optional.of(phoneSubmission));
        when(userRepository.findById(500L)).thenReturn(Optional.of(referrerUser));
        when(userRepository.findById(800L)).thenReturn(Optional.of(candidateWithSamePhone));
        when(identityEvaluationRepository.save(any(ReferralIdentityEvaluationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralIdentityEvaluationDto result = identityService.evaluateIdentityRelationship(authentication, 10L, 53L, null);

        assertThat(result.getPrimaryRelationship()).isEqualTo(IdentityRelationshipType.POTENTIAL_IDENTITY_OVERLAP);
        assertThat(result.getIsSelfReferral()).isFalse(); // Signal, not automatic proof of self-referral
        assertThat(result.getRequiresHumanReview()).isTrue();
        assertThat(result.getFindings()).hasSize(1);
        assertThat(result.getFindings().getFirst().getReasonCode()).isEqualTo("SHARED_UNVERIFIED_PHONE");
    }

    @Test
    @DisplayName("Should confirm distinct participants: clean accounts, NO_SUPPORTED_MATCH, no review required")
    void shouldConfirmDistinctParticipants() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(referralSubmissionRepository.findById(50L)).thenReturn(Optional.of(standardSubmission));
        when(userRepository.findById(500L)).thenReturn(Optional.of(referrerUser));
        when(userRepository.findById(600L)).thenReturn(Optional.of(candidateUser));
        when(identityEvaluationRepository.save(any(ReferralIdentityEvaluationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralIdentityEvaluationDto result = identityService.evaluateIdentityRelationship(authentication, 10L, 50L, null);

        assertThat(result.getPrimaryRelationship()).isEqualTo(IdentityRelationshipType.NO_SUPPORTED_MATCH);
        assertThat(result.getIsSelfReferral()).isFalse();
        assertThat(result.getRequiresHumanReview()).isFalse();
        assertThat(result.getEvaluationStatus()).isEqualTo(IdentityEvaluationStatus.COMPLETED);
        assertThat(result.getFindings()).hasSize(1);
        assertThat(result.getFindings().getFirst().getReasonCode()).isEqualTo("DISTINCT_IDENTITY_VERIFIED");
    }

    @Test
    @DisplayName("Should handle unregistered candidate: INSUFFICIENT_IDENTITY_EVIDENCE without assuming fraud")
    void shouldHandleUnregisteredCandidate() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);

        ReferralSubmissionEntity unregisteredSubmission = ReferralSubmissionEntity.builder()
                .id(54L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(null)
                .candidateEmail("unregistered.candidate@extern.com")
                .candidatePhone("+15557778899")
                .build();

        when(referralSubmissionRepository.findById(54L)).thenReturn(Optional.of(unregisteredSubmission));
        when(userRepository.findById(500L)).thenReturn(Optional.of(referrerUser));
        when(userRepository.findByEmail("unregistered.candidate@extern.com")).thenReturn(Optional.empty());
        when(identityEvaluationRepository.save(any(ReferralIdentityEvaluationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ReferralIdentityEvaluationDto result = identityService.evaluateIdentityRelationship(authentication, 10L, 54L, null);

        assertThat(result.getPrimaryRelationship()).isEqualTo(IdentityRelationshipType.INSUFFICIENT_IDENTITY_EVIDENCE);
        assertThat(result.getEvaluationStatus()).isEqualTo(IdentityEvaluationStatus.INSUFFICIENT_DATA);
        assertThat(result.getIsSelfReferral()).isFalse();
        assertThat(result.getRequiresHumanReview()).isFalse();
        assertThat(result.getFindings()).hasSize(1);
        assertThat(result.getFindings().getFirst().getReasonCode()).isEqualTo("CANDIDATE_UNREGISTERED");
    }

    @Test
    @DisplayName("Should enforce idempotency: return existing evaluation when key matches")
    void shouldReturnExistingIdempotentEvaluation() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);

        ReferralIdentityEvaluationEntity existing = ReferralIdentityEvaluationEntity.builder()
                .id(99L)
                .evaluationReference("RIE-EXISTING-1")
                .referralId(50L)
                .companyId(10L)
                .referrerUserId(500L)
                .candidateUserId(600L)
                .primaryRelationship(IdentityRelationshipType.NO_SUPPORTED_MATCH)
                .isSelfReferral(false)
                .requiresHumanReview(false)
                .findings(Collections.emptyList())
                .build();

        when(identityEvaluationRepository.findByCompanyIdAndIdempotencyKey(10L, "idem-key-123"))
                .thenReturn(Optional.of(existing));

        EvaluateIdentityRequest req = EvaluateIdentityRequest.builder()
                .idempotencyKey("idem-key-123")
                .build();

        ReferralIdentityEvaluationDto result = identityService.evaluateIdentityRelationship(authentication, 10L, 50L, req);

        assertThat(result.getEvaluationReference()).isEqualTo("RIE-EXISTING-1");
        verify(referralSubmissionRepository, never()).findById(any());
    }

    @Test
    @DisplayName("Tenant Isolation: Should throw ReferralNotFoundException for cross-tenant referral")
    void shouldRejectCrossTenantReferral() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(referralSubmissionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> identityService.evaluateIdentityRelationship(authentication, 10L, 999L, null))
                .isInstanceOf(ReferralNotFoundException.class)
                .hasMessageContaining("not found for company #10");
    }

    @Test
    void platformAdminBindsVerifiedTenantBeforeIdentityLookup() {
        UserPrincipal admin = UserPrincipal.builder()
                .id(999L).email("admin@hyrrapp.test").role(Role.SUPER_ADMIN).enabled(true).build();
        when(authentication.getPrincipal()).thenReturn(admin);
        when(referralSubmissionRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> identityService.evaluateIdentityRelationship(authentication, 10L, 999L, null))
                .isInstanceOf(ReferralNotFoundException.class);
        var order = inOrder(tenantIsolationService, referralSubmissionRepository);
        order.verify(tenantIsolationService).resolveTrustedTenantContext(authentication, 10L);
        order.verify(referralSubmissionRepository).findById(999L);
    }

    @Test
    void crossTenantAdminFindingsRequireVerifiedPlatformContext() {
        UserPrincipal admin = UserPrincipal.builder()
                .id(999L).email("admin@hyrrapp.test").role(Role.SUPER_ADMIN).enabled(true).build();
        when(authentication.getPrincipal()).thenReturn(admin);
        var pageable = PageRequest.of(0, 20);
        when(identityFindingRepository.findAll(pageable)).thenReturn(Page.empty(pageable));

        identityService.getAdminIdentityFindings(authentication, null, null, pageable);

        var order = inOrder(tenantIsolationService, identityFindingRepository);
        order.verify(tenantIsolationService).resolveTrustedPlatformContext(authentication);
        order.verify(identityFindingRepository).findAll(pageable);
    }

    @Test
    void companyUserCannotUseCrossTenantAdminFindings() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        assertThatThrownBy(() -> identityService.getAdminIdentityFindings(
                authentication, null, null, PageRequest.of(0, 20)))
                .isInstanceOf(com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException.class);
        verify(identityFindingRepository, never()).findAll(any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    @DisplayName("Should aggregate company identity summary KPIs")
    void shouldCalculateCompanyIdentitySummary() {
        when(authentication.getPrincipal()).thenReturn(recruiterPrincipal);
        when(identityEvaluationRepository.countByCompanyId(10L)).thenReturn(50L);
        when(identityEvaluationRepository.countByCompanyIdAndIsSelfReferralTrue(10L)).thenReturn(3L);
        when(identityEvaluationRepository.countByCompanyIdAndRequiresHumanReviewTrue(10L)).thenReturn(7L);
        when(identityEvaluationRepository.countByCompanyIdAndPrimaryRelationship(10L, IdentityRelationshipType.NO_SUPPORTED_MATCH)).thenReturn(40L);
        when(identityEvaluationRepository.countByCompanyIdAndPrimaryRelationship(10L, IdentityRelationshipType.INSUFFICIENT_IDENTITY_EVIDENCE)).thenReturn(5L);

        ReferralIdentitySummaryDto summary = identityService.getCompanyIdentitySummary(authentication, 10L);

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalEvaluations()).isEqualTo(50L);
        assertThat(summary.getSelfReferralsDetected()).isEqualTo(3L);
        assertThat(summary.getReviewsRequired()).isEqualTo(7L);
        assertThat(summary.getCleanEvaluations()).isEqualTo(40L);
        assertThat(summary.getInsufficientEvidenceCount()).isEqualTo(5L);
    }
}

