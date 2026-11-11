package com.hyrrapp.modules.duplicate.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.duplicate.dto.ApplicationDuplicateCheckRequest;
import com.hyrrapp.modules.duplicate.dto.DuplicateDetectionSummaryDto;
import com.hyrrapp.modules.duplicate.entity.DuplicateFindingEntity;
import com.hyrrapp.modules.duplicate.entity.DuplicateMatchEntity;
import com.hyrrapp.modules.duplicate.entity.ResumeContentFingerprintEntity;
import com.hyrrapp.modules.duplicate.model.DuplicateConfidence;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.duplicate.repository.DuplicateFindingRepository;
import com.hyrrapp.modules.duplicate.repository.DuplicateMatchRepository;
import com.hyrrapp.modules.duplicate.repository.ResumeContentFingerprintRepository;
import com.hyrrapp.modules.duplicate.service.impl.DuplicateDetectionServiceImpl;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import com.hyrrapp.modules.referral.service.ReferralRiskAssessmentService;
import com.hyrrapp.modules.referral.service.ReferralTenantIsolationService;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.DuplicateDetectionCaseEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.DuplicateDetectionCaseRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeFingerprintService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DuplicateDetectionServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserProfileRepository userProfileRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserDocumentRepository userDocumentRepository;

    @Mock
    private ResumeExtractionResultRepository extractionResultRepository;

    @Mock
    private ResumeFingerprintService fingerprintService;

    @Mock
    private DuplicateDetectionCaseRepository caseRepository;

    @Mock
    private DuplicateMatchRepository matchRepository;

    @Mock
    private DuplicateFindingRepository findingRepository;

    @Mock
    private ResumeContentFingerprintRepository fingerprintRepository;

    @Mock
    private ReferralSubmissionRepository referralSubmissionRepository;

    @Mock
    private ReferralRiskAssessmentService riskAssessmentService;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralTenantIsolationService tenantIsolationService;

    @InjectMocks
    private DuplicateDetectionServiceImpl duplicateDetectionService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        candidatePrincipal = UserPrincipal.builder()
                .id(101L)
                .email("alice@candidate.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .build();
    }

    // =========================================================================
    // CANDIDATE DUPLICATE DETECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("Should detect EXACT_ACCOUNT_MATCH when candidates share identical normalized email")
    void evaluateCandidateDuplicates_exactEmailMatch_detected() {
        User source = User.builder().id(101L).email("alice.smith@example.com").firstName("Alice").lastName("Smith").build();
        User target = User.builder().id(202L).email("Alice.Smith@example.com").firstName("Alice").lastName("Smith").build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(source));
        when(userRepository.findAll()).thenReturn(List.of(source, target));
        when(userProfileRepository.findByUserId(any())).thenReturn(Optional.empty());

        when(caseRepository.save(any())).thenAnswer(invocation -> {
            DuplicateDetectionCaseEntity c = invocation.getArgument(0);
            c.setId(1L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });
        when(matchRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateCandidateDuplicates(
                adminPrincipal, 101L, 1L, "CORR-1");

        assertThat(summary.isHasDuplicates()).isTrue();
        assertThat(summary.getPrimaryMatchCategory()).isEqualTo(DuplicateMatchCategory.EXACT_ACCOUNT_MATCH);
        assertThat(summary.getConfidenceLevel()).isEqualTo(DuplicateConfidence.HIGH_CONFIDENCE);
        assertThat(summary.getConfidenceScore()).isGreaterThanOrEqualTo(0.90);
        assertThat(summary.getTotalMatches()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should detect VERIFIED_CONTACT_MATCH when both candidates have verified matching phone")
    void evaluateCandidateDuplicates_verifiedPhoneMatch_detected() {
        User source = User.builder().id(101L).email("alice@work.com").phone("+15551234567").twoFactorEnabled(true).build();
        User target = User.builder().id(202L).email("alice.personal@gmail.com").phone("15551234567").twoFactorEnabled(true).build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(source));
        when(userRepository.findAll()).thenReturn(List.of(source, target));
        when(userProfileRepository.findByUserId(any())).thenReturn(Optional.empty());

        when(caseRepository.save(any())).thenAnswer(invocation -> {
            DuplicateDetectionCaseEntity c = invocation.getArgument(0);
            c.setId(2L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });
        when(matchRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateCandidateDuplicates(
                adminPrincipal, 101L, 1L, "CORR-2");

        assertThat(summary.isHasDuplicates()).isTrue();
        assertThat(summary.getPrimaryMatchCategory()).isEqualTo(DuplicateMatchCategory.VERIFIED_CONTACT_MATCH);
        assertThat(summary.getConfidenceLevel()).isEqualTo(DuplicateConfidence.HIGH_CONFIDENCE);
    }

    @Test
    @DisplayName("Should return NOT_DUPLICATE when candidate profile has distinct attributes")
    void evaluateCandidateDuplicates_cleanCandidate_notDuplicate() {
        User source = User.builder().id(101L).email("alice@unique.com").firstName("Alice").lastName("Smith").build();
        User target = User.builder().id(202L).email("bob@other.com").firstName("Bob").lastName("Jones").build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(source));
        when(userRepository.findAll()).thenReturn(List.of(source, target));
        when(userProfileRepository.findByUserId(any())).thenReturn(Optional.empty());

        when(caseRepository.save(any())).thenAnswer(invocation -> {
            DuplicateDetectionCaseEntity c = invocation.getArgument(0);
            c.setId(3L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });

        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateCandidateDuplicates(
                adminPrincipal, 101L, 1L, "CORR-3");

        assertThat(summary.isHasDuplicates()).isFalse();
        assertThat(summary.getOverallClassification()).isEqualTo(DuplicateReviewStatus.NOT_DUPLICATE);
        assertThat(summary.getConfidenceLevel()).isEqualTo(DuplicateConfidence.NO_MATCH);
    }

    // =========================================================================
    // APPLICATION DUPLICATE DETECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("Should prevent duplicate application submission when active application exists for same job")
    void evaluateApplicationDuplicates_activeApplicationExists_preventsDuplicate() {
        User candidate = User.builder().id(101L).email("cand@example.com").build();
        JobApplication activeApp = JobApplication.builder()
                .id(501L)
                .jobId(50L)
                .user(candidate)
                .companyId(1L)
                .status(ApplicationStatus.APPLIED)
                .build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(candidate));
        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(50L, 101L))
                .thenReturn(List.of(activeApp));

        when(caseRepository.save(any())).thenAnswer(invocation -> {
            DuplicateDetectionCaseEntity c = invocation.getArgument(0);
            c.setId(10L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });
        when(matchRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ApplicationDuplicateCheckRequest req = ApplicationDuplicateCheckRequest.builder()
                .candidateId(101L)
                .jobId(50L)
                .companyId(1L)
                .build();

        DuplicateDetectionSummaryDto result = duplicateDetectionService.evaluateApplicationDuplicates(adminPrincipal, req);

        assertThat(result.isHasDuplicates()).isTrue();
        assertThat(result.getPrimaryMatchCategory()).isEqualTo(DuplicateMatchCategory.ACTIVE_APPLICATION_DUPLICATE);
        assertThat(result.getOverallClassification()).isEqualTo(DuplicateReviewStatus.CONFIRMED_DUPLICATE);
        assertThat(result.getSummary()).contains("Duplicate submission prevented");
    }

    @Test
    @DisplayName("Should permit reapplication when past application was withdrawn or rejected")
    void evaluateApplicationDuplicates_withdrawnApplication_allowsReapplication() {
        User candidate = User.builder().id(101L).email("cand@example.com").build();
        JobApplication pastApp = JobApplication.builder()
                .id(501L)
                .jobId(50L)
                .user(candidate)
                .companyId(1L)
                .status(ApplicationStatus.WITHDRAWN)
                .build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(candidate));
        when(jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(50L, 101L))
                .thenReturn(List.of(pastApp));

        when(caseRepository.save(any())).thenAnswer(invocation -> {
            DuplicateDetectionCaseEntity c = invocation.getArgument(0);
            c.setId(11L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });

        ApplicationDuplicateCheckRequest req = ApplicationDuplicateCheckRequest.builder()
                .candidateId(101L)
                .jobId(50L)
                .companyId(1L)
                .build();

        DuplicateDetectionSummaryDto result = duplicateDetectionService.evaluateApplicationDuplicates(adminPrincipal, req);

        assertThat(result.isHasDuplicates()).isFalse();
        assertThat(result.getOverallClassification()).isEqualTo(DuplicateReviewStatus.NOT_DUPLICATE);
        assertThat(result.getSummary()).contains("Application permitted");
    }

    // =========================================================================
    // RESUME DUPLICATE DETECTION TESTS
    // =========================================================================

    @Test
    @DisplayName("Should detect EXACT_RESUME_FINGERPRINT when distinct candidate has identical SHA-256 text hash")
    void evaluateResumeDuplicates_exactHashCollision_detected() {
        UserDocument doc = UserDocument.builder().id(701L).userId(101L).originalFilename("resume.pdf").build();
        User candidate = User.builder().id(101L).email("cand1@example.com").build();

        ResumeContentFingerprintEntity sourceFp = ResumeContentFingerprintEntity.builder()
                .documentId(701L)
                .candidateId(101L)
                .binarySha256("bin-sha-1")
                .normalizedTextSha256("norm-sha-shared")
                .build();

        ResumeContentFingerprintEntity collisionFp = ResumeContentFingerprintEntity.builder()
                .documentId(802L)
                .candidateId(202L)
                .binarySha256("bin-sha-2")
                .normalizedTextSha256("norm-sha-shared")
                .build();

        when(userDocumentRepository.findById(701L)).thenReturn(Optional.of(doc));
        when(userRepository.findById(101L)).thenReturn(Optional.of(candidate));
        when(fingerprintRepository.findByDocumentId(701L)).thenReturn(Optional.of(sourceFp));
        when(fingerprintRepository.findByNormalizedTextSha256AndCandidateIdNot("norm-sha-shared", 101L))
                .thenReturn(List.of(collisionFp));

        when(caseRepository.save(any())).thenAnswer(invocation -> {
            DuplicateDetectionCaseEntity c = invocation.getArgument(0);
            c.setId(20L);
            c.setCreatedAt(LocalDateTime.now());
            return c;
        });
        when(matchRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DuplicateDetectionSummaryDto summary = duplicateDetectionService.evaluateResumeDuplicates(
                adminPrincipal, 701L, 1L, "CORR-RES");

        assertThat(summary.isHasDuplicates()).isTrue();
        assertThat(summary.getPrimaryMatchCategory()).isEqualTo(DuplicateMatchCategory.EXACT_RESUME_FINGERPRINT);
        assertThat(summary.getConfidenceLevel()).isEqualTo(DuplicateConfidence.HIGH_CONFIDENCE);
    }

    // =========================================================================
    // ACCESS & SECURITY TESTS
    // =========================================================================

    @Test
    @DisplayName("Should throw ReferralAccessDeniedException when unauthorized user checks candidate")
    void evaluateCandidateDuplicates_unauthorizedCaller_throwsAccessDenied() {
        User candidate = User.builder().id(999L).email("other@candidate.com").build();
        when(userRepository.findById(999L)).thenReturn(Optional.of(candidate));

        // candidatePrincipal (ID 101) attempts to inspect candidate ID 999
        assertThatThrownBy(() -> duplicateDetectionService.evaluateCandidateDuplicates(candidatePrincipal, 999L, 1L, "CORR-SEC"))
                .isInstanceOf(ReferralAccessDeniedException.class)
                .hasMessageContaining("User lacks authorization");
    }

    @Test
    @DisplayName("Should reject request with BadRequestException when candidate ID is null")
    void evaluateCandidateDuplicates_nullCandidateId_throwsBadRequest() {
        assertThatThrownBy(() -> duplicateDetectionService.evaluateCandidateDuplicates(adminPrincipal, null, 1L, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Candidate ID cannot be null");
    }
}

