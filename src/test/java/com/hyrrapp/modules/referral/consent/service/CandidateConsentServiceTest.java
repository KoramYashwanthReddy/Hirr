package com.hyrrapp.modules.referral.consent.service;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateConsentEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateDisclosureEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralConsentHistoryEntity;
import com.hyrrapp.modules.referral.consent.model.ConsentPurpose;
import com.hyrrapp.modules.referral.consent.model.ConsentStatus;
import com.hyrrapp.modules.referral.consent.model.DisclosureStatus;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateConsentRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateDisclosureRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralConsentHistoryRepository;
import com.hyrrapp.modules.referral.consent.service.impl.CandidateConsentServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CandidateConsentServiceTest {

    @Mock
    private ReferralCandidateConsentRepository consentRepository;

    @Mock
    private ReferralConsentHistoryRepository historyRepository;

    @Mock
    private ReferralCandidateDisclosureRepository disclosureRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;

    @Mock
    private TransactionalOutboxService outboxService;

    private CandidateConsentServiceImpl consentService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal adminPrincipal;
    private JobApplication sampleApplication;

    @BeforeEach
    void setUp() {
        consentService = new CandidateConsentServiceImpl(
                consentRepository,
                historyRepository,
                disclosureRepository,
                jobApplicationRepository,
                linkageRepository,
                outboxService
        );

        candidatePrincipal = UserPrincipal.builder()
                .id(50L)
                .email("cand@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_CANDIDATE")))
                .build();

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        sampleApplication = JobApplication.builder()
                .id(101L)
                .userId(50L)
                .companyId(5L)
                .jobId(200L)
                .build();
    }

    @Test
    @DisplayName("captureConsent affirmatively records consent and emits outbox event")
    void captureConsent_success() {
        CaptureConsentRequest request = CaptureConsentRequest.builder()
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .applicationId(101L)
                .policyVersion("v1")
                .presentedTextSnapshot("I agree to data processing for recruitment.")
                .build();

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(sampleApplication));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(101L)).thenReturn(Optional.empty());
        when(consentRepository.findByJobApplicationIdAndConsentPurpose(101L, ConsentPurpose.RECRUITMENT_APPLICATION))
                .thenReturn(List.of());

        when(consentRepository.save(any(ReferralCandidateConsentEntity.class))).thenAnswer(inv -> {
            ReferralCandidateConsentEntity e = inv.getArgument(0);
            e.setId(10L);
            e.setCreatedAt(LocalDateTime.now());
            return e;
        });

        CandidateConsentDto result = consentService.captureConsent(request, "127.0.0.1", "Mozilla/5.0", candidatePrincipal);

        assertNotNull(result);
        assertEquals(10L, result.getId());
        assertEquals(ConsentStatus.GRANTED, result.getConsentStatus());
        assertEquals(ConsentPurpose.RECRUITMENT_APPLICATION, result.getConsentPurpose());
        assertNotNull(result.getPresentedTextHash());

        verify(consentRepository).save(any(ReferralCandidateConsentEntity.class));
        verify(historyRepository).save(any(ReferralConsentHistoryEntity.class));
        verify(outboxService).recordEnvelope(any());
    }

    @Test
    @DisplayName("captureConsent supersedes previous active consent for same purpose")
    void captureConsent_supersedesPrevious() {
        CaptureConsentRequest request = CaptureConsentRequest.builder()
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .applicationId(101L)
                .policyVersion("v2")
                .presentedTextSnapshot("Updated consent terms")
                .build();

        ReferralCandidateConsentEntity oldConsent = ReferralCandidateConsentEntity.builder()
                .id(9L)
                .candidateUserId(50L)
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .consentStatus(ConsentStatus.GRANTED)
                .build();

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(sampleApplication));
        when(consentRepository.findByJobApplicationIdAndConsentPurpose(101L, ConsentPurpose.RECRUITMENT_APPLICATION))
                .thenReturn(List.of(oldConsent));

        when(consentRepository.save(any(ReferralCandidateConsentEntity.class))).thenAnswer(inv -> {
            ReferralCandidateConsentEntity e = inv.getArgument(0);
            if (e.getId() == null) {
                e.setId(11L);
            }
            return e;
        });

        CandidateConsentDto result = consentService.captureConsent(request, "127.0.0.1", "Mozilla/5.0", candidatePrincipal);

        assertNotNull(result);
        assertEquals(ConsentStatus.SUPERSEDED, oldConsent.getConsentStatus());
        verify(consentRepository, atLeast(2)).save(any(ReferralCandidateConsentEntity.class));
    }

    @Test
    @DisplayName("withdrawConsent marks status WITHDRAWN and preserves history")
    void withdrawConsent_success() {
        ReferralCandidateConsentEntity existing = ReferralCandidateConsentEntity.builder()
                .id(10L)
                .candidateUserId(50L)
                .companyId(5L)
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .consentStatus(ConsentStatus.GRANTED)
                .policyVersion("v1")
                .build();

        when(consentRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(consentRepository.save(any(ReferralCandidateConsentEntity.class))).thenReturn(existing);

        WithdrawConsentRequest request = WithdrawConsentRequest.builder()
                .withdrawalReason("Withdrawing my application")
                .build();

        CandidateConsentDto result = consentService.withdrawConsent(10L, request, "127.0.0.1", "Mozilla/5.0", candidatePrincipal);

        assertNotNull(result);
        assertEquals(ConsentStatus.WITHDRAWN, existing.getConsentStatus());
        assertEquals("Withdrawing my application", existing.getWithdrawalReason());

        verify(historyRepository).save(any(ReferralConsentHistoryEntity.class));
        verify(outboxService).recordEnvelope(any());
    }

    @Test
    @DisplayName("withdrawConsent rejects unauthorized non-owner candidate")
    void withdrawConsent_accessDenied() {
        ReferralCandidateConsentEntity existing = ReferralCandidateConsentEntity.builder()
                .id(10L)
                .candidateUserId(99L) // different candidate
                .consentPurpose(ConsentPurpose.RECRUITMENT_APPLICATION)
                .consentStatus(ConsentStatus.GRANTED)
                .build();

        when(consentRepository.findById(10L)).thenReturn(Optional.of(existing));

        assertThrows(ReferralAccessDeniedException.class, () ->
                consentService.withdrawConsent(10L, null, "127.0.0.1", "Mozilla/5.0", candidatePrincipal));
    }

    @Test
    @DisplayName("recordReferralDisclosure creates notice in PRESENTED status")
    void recordReferralDisclosure_success() {
        when(disclosureRepository.findFirstByJobApplicationIdOrderByCreatedAtDesc(101L)).thenReturn(Optional.empty());
        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(sampleApplication));

        when(disclosureRepository.save(any(ReferralCandidateDisclosureEntity.class))).thenAnswer(inv -> {
            ReferralCandidateDisclosureEntity d = inv.getArgument(0);
            d.setId(15L);
            return d;
        });

        ReferralDisclosureDto result = consentService.recordReferralDisclosure(
                101L, 5L, 50L, 20L, "John D.", 100L, "SUMMER_BONUS", "Referred by John"
        );

        assertNotNull(result);
        assertEquals(15L, result.getId());
        assertEquals(DisclosureStatus.PRESENTED, result.getDisclosureStatus());
        assertEquals("John D.", result.getReferrerDisplayName());
    }

    @Test
    @DisplayName("acknowledgeReferralDisclosure transitions status to ACKNOWLEDGED")
    void acknowledgeReferralDisclosure_success() {
        ReferralCandidateDisclosureEntity disclosure = ReferralCandidateDisclosureEntity.builder()
                .id(15L)
                .jobApplicationId(101L)
                .referralSubmissionId(5L)
                .candidateUserId(50L)
                .companyId(5L)
                .disclosureStatus(DisclosureStatus.PRESENTED)
                .build();

        when(disclosureRepository.findFirstByJobApplicationIdOrderByCreatedAtDesc(101L)).thenReturn(Optional.of(disclosure));
        when(disclosureRepository.save(any(ReferralCandidateDisclosureEntity.class))).thenReturn(disclosure);

        AcknowledgeDisclosureRequest request = AcknowledgeDisclosureRequest.builder()
                .jobApplicationId(101L)
                .referralSubmissionId(5L)
                .build();

        ReferralDisclosureDto result = consentService.acknowledgeReferralDisclosure(request, "127.0.0.1", "Mozilla/5.0", candidatePrincipal);

        assertNotNull(result);
        assertEquals(DisclosureStatus.ACKNOWLEDGED, result.getDisclosureStatus());
        verify(outboxService).recordEnvelope(any());
    }

    @Test
    @DisplayName("getConsentsForCandidate verifies candidate user ownership")
    void getConsentsForCandidate_checksOwnership() {
        assertThrows(ReferralAccessDeniedException.class, () ->
                consentService.getConsentsForCandidate(99L, candidatePrincipal));

        when(consentRepository.findByCandidateUserIdOrderByCreatedAtDesc(50L)).thenReturn(List.of());
        List<CandidateConsentDto> list = consentService.getConsentsForCandidate(50L, candidatePrincipal);
        assertNotNull(list);
    }
}

