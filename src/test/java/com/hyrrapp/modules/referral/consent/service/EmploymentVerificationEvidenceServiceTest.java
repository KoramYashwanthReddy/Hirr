package com.hyrrapp.modules.referral.consent.service;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.referral.consent.dto.*;
import com.hyrrapp.modules.referral.consent.entity.ReferralCandidateDisclosureEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralEvidenceAccessAuditEntity;
import com.hyrrapp.modules.referral.consent.entity.ReferralVerificationEvidenceEntity;
import com.hyrrapp.modules.referral.consent.model.*;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateConsentRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralCandidateDisclosureRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralEvidenceAccessAuditRepository;
import com.hyrrapp.modules.referral.consent.repository.ReferralVerificationEvidenceRepository;
import com.hyrrapp.modules.referral.consent.service.impl.EmploymentVerificationEvidenceServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import com.hyrrapp.modules.referral.linking.entity.ReferralApplicationLinkageEntity;
import com.hyrrapp.modules.referral.linking.repository.ReferralApplicationLinkageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmploymentVerificationEvidenceServiceTest {

    @Mock
    private ReferralVerificationEvidenceRepository evidenceRepository;

    @Mock
    private ReferralEvidenceAccessAuditRepository auditRepository;

    @Mock
    private ReferralCandidateConsentRepository consentRepository;

    @Mock
    private ReferralCandidateDisclosureRepository disclosureRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private ReferralApplicationLinkageRepository linkageRepository;

    @Mock
    private TransactionalOutboxService outboxService;

    private EmploymentVerificationEvidenceServiceImpl evidenceService;

    private UserPrincipal candidatePrincipal;
    private UserPrincipal recruiterPrincipal;
    private UserPrincipal adminPrincipal;
    private JobApplication sampleApplication;

    @BeforeEach
    void setUp() {
        evidenceService = new EmploymentVerificationEvidenceServiceImpl(
                evidenceRepository,
                auditRepository,
                consentRepository,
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

        recruiterPrincipal = UserPrincipal.builder()
                .id(10L)
                .email("recruiter@example.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_RECRUITER")))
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
    @DisplayName("submitEvidence successfully registers document in PENDING_REVIEW status")
    void submitEvidence_success() {
        SubmitEvidenceRequest request = SubmitEvidenceRequest.builder()
                .jobApplicationId(101L)
                .evidenceCategory(EvidenceCategory.OFFER_LETTER)
                .fileName("offer_signed.pdf")
                .contentType("application/pdf")
                .fileSizeBytes(1048576L)
                .documentReference("vault://evidence/offer_101.pdf")
                .build();

        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(sampleApplication));
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(101L)).thenReturn(Optional.empty());

        when(evidenceRepository.save(any(ReferralVerificationEvidenceEntity.class))).thenAnswer(inv -> {
            ReferralVerificationEvidenceEntity ev = inv.getArgument(0);
            ev.setId(25L);
            ev.setCreatedAt(LocalDateTime.now());
            return ev;
        });

        VerificationEvidenceDto result = evidenceService.submitEvidence(request, candidatePrincipal);

        assertNotNull(result);
        assertEquals(25L, result.getId());
        assertEquals(EvidenceVerificationStatus.PENDING_REVIEW, result.getVerificationStatus());
        assertEquals(EvidenceCategory.OFFER_LETTER, result.getEvidenceCategory());

        verify(evidenceRepository).save(any(ReferralVerificationEvidenceEntity.class));
        verify(auditRepository).save(any(ReferralEvidenceAccessAuditEntity.class));
        verify(outboxService).recordEnvelope(any());
    }

    @Test
    @DisplayName("submitEvidence rejects oversized files exceeding 25MB")
    void submitEvidence_fileSizeLimitExceeded() {
        SubmitEvidenceRequest request = SubmitEvidenceRequest.builder()
                .jobApplicationId(101L)
                .evidenceCategory(EvidenceCategory.OFFER_LETTER)
                .fileName("huge_video.pdf")
                .contentType("application/pdf")
                .fileSizeBytes(30 * 1024 * 1024L) // 30 MB
                .documentReference("vault://evidence/huge.pdf")
                .build();

        assertThrows(ReferralValidationException.class, () ->
                evidenceService.submitEvidence(request, candidatePrincipal));
    }

    @Test
    @DisplayName("submitEvidence rejects unsupported MIME types")
    void submitEvidence_unsupportedContentType() {
        SubmitEvidenceRequest request = SubmitEvidenceRequest.builder()
                .jobApplicationId(101L)
                .evidenceCategory(EvidenceCategory.OFFER_LETTER)
                .fileName("malicious.exe")
                .contentType("application/x-msdownload")
                .fileSizeBytes(5000L)
                .documentReference("vault://evidence/malicious.exe")
                .build();

        assertThrows(ReferralValidationException.class, () ->
                evidenceService.submitEvidence(request, candidatePrincipal));
    }

    @Test
    @DisplayName("reviewEvidence records ACCEPTED decision with reviewer notes")
    void reviewEvidence_accepted() {
        ReferralVerificationEvidenceEntity entity = ReferralVerificationEvidenceEntity.builder()
                .id(25L)
                .companyId(5L)
                .jobApplicationId(101L)
                .candidateUserId(50L)
                .verificationStatus(EvidenceVerificationStatus.PENDING_REVIEW)
                .build();

        when(evidenceRepository.findById(25L)).thenReturn(Optional.of(entity));
        when(evidenceRepository.save(any(ReferralVerificationEvidenceEntity.class))).thenReturn(entity);

        ReviewEvidenceRequest request = ReviewEvidenceRequest.builder()
                .decision(EvidenceVerificationStatus.ACCEPTED)
                .reviewNotes("Verified by HR recruiter")
                .build();

        VerificationEvidenceDto result = evidenceService.reviewEvidence(25L, request, recruiterPrincipal);

        assertNotNull(result);
        assertEquals(EvidenceVerificationStatus.ACCEPTED, entity.getVerificationStatus());
        assertEquals("Verified by HR recruiter", entity.getReviewDecisionNotes());
        assertEquals(10L, entity.getReviewedByUserId());

        verify(auditRepository).save(any(ReferralEvidenceAccessAuditEntity.class));
        verify(outboxService).recordEnvelope(any());
    }

    @Test
    @DisplayName("reviewEvidence rejects non-privileged user roles")
    void reviewEvidence_unauthorizedRole() {
        ReviewEvidenceRequest request = ReviewEvidenceRequest.builder()
                .decision(EvidenceVerificationStatus.ACCEPTED)
                .build();

        assertThrows(ReferralAccessDeniedException.class, () ->
                evidenceService.reviewEvidence(25L, request, candidatePrincipal));
    }

    @Test
    @DisplayName("getEvidenceById records audit access row on inspection")
    void getEvidenceById_recordsAudit() {
        ReferralVerificationEvidenceEntity entity = ReferralVerificationEvidenceEntity.builder()
                .id(25L)
                .companyId(5L)
                .candidateUserId(50L)
                .build();

        when(evidenceRepository.findById(25L)).thenReturn(Optional.of(entity));

        VerificationEvidenceDto result = evidenceService.getEvidenceById(25L, "Compliance Audit", "192.168.1.1", "Chrome/120", recruiterPrincipal);

        assertNotNull(result);
        ArgumentCaptor<ReferralEvidenceAccessAuditEntity> captor = ArgumentCaptor.forClass(ReferralEvidenceAccessAuditEntity.class);
        verify(auditRepository).save(captor.capture());
        ReferralEvidenceAccessAuditEntity savedAudit = captor.getValue();
        assertEquals(25L, savedAudit.getEvidenceId());
        assertEquals(EvidenceAccessType.METADATA_VIEW, savedAudit.getAccessType());
        assertEquals("Compliance Audit", savedAudit.getAccessReason());
    }

    @Test
    @DisplayName("getComplianceSummary evaluates consent, disclosure, and evidence compliance accurately")
    void getComplianceSummary_evaluatesCompliance() {
        when(jobApplicationRepository.findById(101L)).thenReturn(Optional.of(sampleApplication));

        ReferralApplicationLinkageEntity linkage = ReferralApplicationLinkageEntity.builder()
                .id(1L)
                .referralSubmissionId(8L)
                .jobApplicationId(101L)
                .isAuthoritative(true)
                .build();
        when(linkageRepository.findFirstByJobApplicationIdAndIsAuthoritativeTrue(101L)).thenReturn(Optional.of(linkage));

        when(consentRepository.existsByJobApplicationIdAndConsentPurposeAndConsentStatus(
                101L, ConsentPurpose.RECRUITMENT_APPLICATION, ConsentStatus.GRANTED)).thenReturn(true);
        when(consentRepository.existsByJobApplicationIdAndConsentPurposeAndConsentStatus(
                101L, ConsentPurpose.REFERRAL_ATTRIBUTION, ConsentStatus.GRANTED)).thenReturn(true);
        when(consentRepository.existsByJobApplicationIdAndConsentPurposeAndConsentStatus(
                101L, ConsentPurpose.VERIFICATION_EVIDENCE_PROCESSING, ConsentStatus.GRANTED)).thenReturn(true);

        ReferralCandidateDisclosureEntity disclosure = ReferralCandidateDisclosureEntity.builder()
                .disclosureStatus(DisclosureStatus.ACKNOWLEDGED)
                .build();
        when(disclosureRepository.findFirstByJobApplicationIdOrderByCreatedAtDesc(101L)).thenReturn(Optional.of(disclosure));

        ReferralVerificationEvidenceEntity ev = ReferralVerificationEvidenceEntity.builder()
                .id(25L)
                .verificationStatus(EvidenceVerificationStatus.ACCEPTED)
                .build();
        when(evidenceRepository.findByJobApplicationIdOrderByCreatedAtDesc(101L)).thenReturn(List.of(ev));

        ConsentVerificationComplianceSummaryDto summary = evidenceService.getComplianceSummary(101L, candidatePrincipal);

        assertNotNull(summary);
        assertTrue(summary.isConsentCompliant());
        assertTrue(summary.isDisclosureCompliant());
        assertTrue(summary.isEvidenceCompliant());
        assertTrue(summary.isOverallCompliant());
        assertEquals(0, summary.getComplianceIssues().size());
        assertEquals(1, summary.getAcceptedEvidenceCount());
    }
}

