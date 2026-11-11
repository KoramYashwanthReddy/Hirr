package com.hyrrapp.modules.referral.privacy;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateConsentEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralVerificationEvidenceEntity;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateConsentRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralVerificationEvidenceRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.notification.repository.ReferralNotificationLogRepository;
import com.hyrrapp.modules.referral.privacy.dto.*;
import com.hyrrapp.modules.referral.privacy.entity.ReferralDataLifecycleLogEntity;
import com.hyrrapp.modules.referral.privacy.entity.ReferralLegalHoldEntity;
import com.hyrrapp.modules.referral.privacy.entity.ReferralPrivacyRequestEntity;
import com.hyrrapp.modules.referral.privacy.entity.ReferralRetentionPolicyEntity;
import com.hyrrapp.modules.referral.privacy.enums.ReferralLegalHoldScope;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
import com.hyrrapp.modules.referral.privacy.enums.ReferralRetentionAction;
import com.hyrrapp.modules.referral.privacy.repository.ReferralDataLifecycleLogRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralLegalHoldRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralPrivacyRequestRepository;
import com.hyrrapp.modules.referral.privacy.repository.ReferralRetentionPolicyRepository;
import com.hyrrapp.modules.referral.privacy.service.impl.ReferralPrivacyServiceImpl;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReferralPrivacyServiceTest {

    @Mock
    private ReferralRetentionPolicyRepository retentionPolicyRepository;
    @Mock
    private ReferralLegalHoldRepository legalHoldRepository;
    @Mock
    private ReferralPrivacyRequestRepository privacyRequestRepository;
    @Mock
    private ReferralDataLifecycleLogRepository lifecycleLogRepository;
    @Mock
    private ReferralSubmissionRepository submissionRepository;
    @Mock
    private ReferralVerificationEvidenceRepository evidenceRepository;
    @Mock
    private ReferralCandidateConsentRepository consentRepository;
    @Mock
    private ReferralNotificationLogRepository notificationLogRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private UserRepository userRepository;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private ReferralPrivacyServiceImpl privacyService;

    private User candidateUser;

    @BeforeEach
    void setUp() {
        candidateUser = User.builder()
                .id(101L)
                .email("candidate@example.com")
                .firstName("Alice")
                .lastName("Smith")
                .build();
    }

    @Test
    @DisplayName("submitPrivacyRequest: candidate erasure anonymizes submissions, purges evidence, withdraws consent and preserves ledger")
    void submitPrivacyRequest_candidateErasure_anonymizesAndPurges() {
        when(authentication.getName()).thenReturn("candidate@example.com");
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(privacyRequestRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        when(legalHoldRepository.existsActiveHold(eq(ReferralLegalHoldScope.CANDIDATE), eq(101L))).thenReturn(false);

        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(201L)
                .candidateUserId(101L)
                .candidateFirstName("Alice")
                .candidateLastName("Smith")
                .candidateEmail("candidate@example.com")
                .candidatePhone("+1234567890")
                .notes("Strong candidate")
                .build();
        when(submissionRepository.findByCandidateUserId(101L)).thenReturn(List.of(sub));

        ReferralVerificationEvidenceEntity evidence = ReferralVerificationEvidenceEntity.builder()
                .id(301L)
                .candidateUserId(101L)
                .documentReference("s3://evidence/doc301.pdf")
                .fileName("offer_letter.pdf")
                .reviewDecisionNotes("Legitimate offer verified")
                .isArchived(false)
                .build();
        when(evidenceRepository.findByCandidateUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(evidence));

        ReferralCandidateConsentEntity consent = ReferralCandidateConsentEntity.builder()
                .id(401L)
                .candidateUserId(101L)
                .consentStatus(ConsentStatus.GRANTED)
                .presentedTextSnapshot("I agree to terms")
                .build();
        when(consentRepository.findByCandidateUserIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(consent));

        when(ledgerTransactionRepository.countByOwnerUserId(101L)).thenReturn(5L);

        when(privacyRequestRepository.save(any(ReferralPrivacyRequestEntity.class)))
                .thenAnswer(inv -> {
                    ReferralPrivacyRequestEntity entity = inv.getArgument(0);
                    entity.setId(501L);
                    return entity;
                });

        SubmitReferralPrivacyRequest request = SubmitReferralPrivacyRequest.builder()
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .reason("GDPR Right to be Forgotten")
                .idempotencyKey("KEY-ERASURE-001")
                .build();

        ReferralPrivacyRequestDto result = privacyService.submitPrivacyRequest(request, authentication);

        assertThat(result).isNotNull();
        assertThat(result.getStatus()).isEqualTo(ReferralPrivacyRequestStatus.COMPLETED);
        assertThat(result.getAnonymizedRecordsCount()).isEqualTo(1);
        assertThat(result.getPurgedFilesCount()).isEqualTo(1);

        // Verify entity mutations
        assertThat(sub.getCandidateFirstName()).isEqualTo("[ANONYMIZED]");
        assertThat(sub.getCandidateLastName()).isEqualTo("[CANDIDATE]");
        assertThat(sub.getCandidateEmail()).isEqualTo("anonymized-201@anonymized.local");
        assertThat(sub.getCandidatePhone()).isNull();
        assertThat(sub.getNotes()).isEqualTo("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");

        assertThat(evidence.getDocumentReference()).isEqualTo("[PURGED]");
        assertThat(evidence.getFileName()).isEqualTo("[PURGED]");
        assertThat(evidence.getIsArchived()).isTrue();

        assertThat(consent.getConsentStatus()).isEqualTo(ConsentStatus.WITHDRAWN);
        assertThat(consent.getWithdrawalReason()).isEqualTo("GDPR Candidate Erasure");
        assertThat(consent.getPresentedTextSnapshot()).isEqualTo("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");

        // Verify lifecycle log was created
        verify(lifecycleLogRepository).save(any(ReferralDataLifecycleLogEntity.class));
    }

    @Test
    @DisplayName("submitPrivacyRequest: blocked by active legal hold")
    void submitPrivacyRequest_blockedByLegalHold() {
        when(authentication.getName()).thenReturn("candidate@example.com");
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));
        when(legalHoldRepository.existsActiveHold(eq(ReferralLegalHoldScope.CANDIDATE), eq(101L))).thenReturn(true);

        when(privacyRequestRepository.save(any(ReferralPrivacyRequestEntity.class)))
                .thenAnswer(inv -> {
                    ReferralPrivacyRequestEntity entity = inv.getArgument(0);
                    entity.setId(502L);
                    return entity;
                });

        SubmitReferralPrivacyRequest request = SubmitReferralPrivacyRequest.builder()
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .reason("Requesting erasure")
                .build();

        ReferralPrivacyRequestDto result = privacyService.submitPrivacyRequest(request, authentication);

        assertThat(result.getStatus()).isEqualTo(ReferralPrivacyRequestStatus.BLOCKED_BY_LEGAL_HOLD);
        assertThat(result.isLegalHoldBlocked()).isTrue();
        assertThat(result.getRejectionReason()).contains("Active legal hold prevents erasure");

        // No anonymization should occur
        verifyNoInteractions(submissionRepository);
        verifyNoInteractions(evidenceRepository);
    }

    @Test
    @DisplayName("submitPrivacyRequest: returns existing request on duplicate idempotency key")
    void submitPrivacyRequest_idempotencyDetection() {
        when(authentication.getName()).thenReturn("candidate@example.com");
        when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidateUser));

        ReferralPrivacyRequestEntity existing = ReferralPrivacyRequestEntity.builder()
                .id(503L)
                .requestRef("REQ-PRV-EXISTING")
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .status(ReferralPrivacyRequestStatus.COMPLETED)
                .candidateUserId(101L)
                .idempotencyKey("KEY-DUP-1")
                .build();
        when(privacyRequestRepository.findByIdempotencyKey("KEY-DUP-1")).thenReturn(Optional.of(existing));

        SubmitReferralPrivacyRequest request = SubmitReferralPrivacyRequest.builder()
                .requestType(ReferralPrivacyRequestType.CANDIDATE_ERASURE)
                .idempotencyKey("KEY-DUP-1")
                .build();

        ReferralPrivacyRequestDto result = privacyService.submitPrivacyRequest(request, authentication);

        assertThat(result.getRequestRef()).isEqualTo("REQ-PRV-EXISTING");
        assertThat(result.getStatus()).isEqualTo(ReferralPrivacyRequestStatus.COMPLETED);
        verify(privacyRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("getCandidatePrivacyRequests: rejects access when caller is neither owner nor super admin")
    void getCandidatePrivacyRequests_unauthorizedUser_throwsAccessDenied() {
        when(authentication.getName()).thenReturn("intruder@example.com");
        User intruder = User.builder().id(999L).email("intruder@example.com").build();
        when(userRepository.findByEmail("intruder@example.com")).thenReturn(Optional.of(intruder));
        doReturn(Collections.emptyList()).when(authentication).getAuthorities();

        assertThatThrownBy(() -> privacyService.getCandidatePrivacyRequests(101L, authentication, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Cannot inspect privacy requests of another user");
    }

    @Test
    @DisplayName("applyLegalHold and releaseLegalHold: full lifecycle management")
    void legalHold_applyAndRelease() {
        when(legalHoldRepository.save(any(ReferralLegalHoldEntity.class)))
                .thenAnswer(inv -> {
                    ReferralLegalHoldEntity e = inv.getArgument(0);
                    e.setId(601L);
                    return e;
                });

        ApplyLegalHoldRequest applyReq = ApplyLegalHoldRequest.builder()
                .scope(ReferralLegalHoldScope.CANDIDATE)
                .targetId(101L)
                .reason("Ongoing labor court litigation")
                .build();

        ReferralLegalHoldDto hold = privacyService.applyLegalHold(applyReq, 1L, "superadmin@hyrrapp.internal");
        assertThat(hold).isNotNull();
        assertThat(hold.isActive()).isTrue();
        assertThat(hold.getScope()).isEqualTo(ReferralLegalHoldScope.CANDIDATE);
        assertThat(hold.getTargetId()).isEqualTo(101L);

        // Now release hold
        ReferralLegalHoldEntity existingHold = ReferralLegalHoldEntity.builder()
                .id(601L)
                .scope(ReferralLegalHoldScope.CANDIDATE)
                .targetId(101L)
                .reason("Ongoing labor court litigation")
                .active(true)
                .build();
        when(legalHoldRepository.findById(601L)).thenReturn(Optional.of(existingHold));

        ReleaseLegalHoldRequest releaseReq = ReleaseLegalHoldRequest.builder()
                .releaseReason("Litigation concluded with mutual agreement")
                .build();

        ReferralLegalHoldDto released = privacyService.releaseLegalHold(601L, releaseReq, 1L);
        assertThat(released.isActive()).isFalse();
        assertThat(released.getReleaseReason()).isEqualTo("Litigation concluded with mutual agreement");
    }

    @Test
    @DisplayName("executeRetentionSweep: dryRun counts eligible items without modifying records")
    void executeRetentionSweep_dryRun() {
        ReferralRetentionPolicyEntity subPolicy = ReferralRetentionPolicyEntity.builder()
                .id(1L)
                .categoryName("CANDIDATE_SUBMISSION")
                .retentionDays(180)
                .enabled(true)
                .build();
        ReferralRetentionPolicyEntity evidencePolicy = ReferralRetentionPolicyEntity.builder()
                .id(2L)
                .categoryName("VERIFICATION_EVIDENCE")
                .retentionDays(365)
                .enabled(true)
                .build();

        when(retentionPolicyRepository.count()).thenReturn(2L);
        when(retentionPolicyRepository.findByEnabledTrue()).thenReturn(List.of(subPolicy, evidencePolicy));

        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(202L)
                .candidateUserId(102L)
                .candidateFirstName("Bob")
                .build();
        when(submissionRepository.findBySubmittedAtBefore(any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.of(sub));

        ReferralVerificationEvidenceEntity ev = ReferralVerificationEvidenceEntity.builder()
                .id(302L)
                .candidateUserId(102L)
                .documentReference("s3://doc.pdf")
                .build();
        when(evidenceRepository.findByRetentionExpiresAtBeforeAndIsArchivedFalse(any(LocalDateTime.class), any(Pageable.class)))
                .thenReturn(List.of(ev));

        RetentionSweepResultDto result = privacyService.executeRetentionSweep(true, 100, "CRON_WORKER");

        assertThat(result.isDryRun()).isTrue();
        assertThat(result.getEligibleSubmissionsCount()).isEqualTo(1);
        assertThat(result.getEligibleEvidenceDocumentsCount()).isEqualTo(1);
        assertThat(result.getTotalRecordsAnonymized()).isEqualTo(0);
        assertThat(result.getTotalFilesPurged()).isEqualTo(0);

        // Ensure no modifications were saved
        verify(submissionRepository, never()).save(any());
        verify(evidenceRepository, never()).save(any());
    }

    @Test
    @DisplayName("updateRetentionPolicy: updates days and action correctly")
    void updateRetentionPolicy_modifiesFields() {
        ReferralRetentionPolicyEntity existing = ReferralRetentionPolicyEntity.builder()
                .id(10L)
                .policyCode("RET-TEST")
                .categoryName("CANDIDATE_SUBMISSION")
                .retentionDays(180)
                .action(ReferralRetentionAction.ANONYMIZE)
                .enabled(true)
                .build();
        when(retentionPolicyRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(retentionPolicyRepository.save(any(ReferralRetentionPolicyEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateReferralRetentionPolicyRequest update = UpdateReferralRetentionPolicyRequest.builder()
                .retentionDays(90)
                .action(ReferralRetentionAction.PURGE)
                .enabled(false)
                .description("Updated test policy")
                .build();

        ReferralRetentionPolicyDto result = privacyService.updateRetentionPolicy(10L, update);

        assertThat(result.getRetentionDays()).isEqualTo(90);
        assertThat(result.getAction()).isEqualTo(ReferralRetentionAction.PURGE);
        assertThat(result.isEnabled()).isFalse();
        assertThat(result.getDescription()).isEqualTo("Updated test policy");
    }
}

