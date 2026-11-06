package com.hyrrapp.modules.resumeintelligence.duplicate;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.*;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.DuplicateDetectionCaseEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateCategory;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateConfidenceLevel;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.CandidateReconciliationAuditRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.DuplicateDetectionCaseRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.ResumeFingerprintService;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.impl.ResumeDuplicateDetectionServiceImpl;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.impl.ResumeFingerprintServiceImpl;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeExtractionResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeExtractionResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 23: Resume Duplicate Detection Service Tests")
class ResumeDuplicateDetectionServiceTest {

    @Mock private DuplicateDetectionCaseRepository duplicateCaseRepository;
    @Mock private CandidateReconciliationAuditRepository auditRepository;
    @Mock private UserDocumentRepository userDocumentRepository;
    @Mock private ResumeVersionRepository resumeVersionRepository;
    @Mock private ResumeExtractionResultRepository extractionResultRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private UserSkillRepository userSkillRepository;
    @Mock private UserExperienceRepository userExperienceRepository;
    @Mock private UserEducationRepository userEducationRepository;
    @Mock private RecommendationSecurityValidator securityValidator;

    @Mock private ObjectProvider<ResumeContactExtractionRepository> contactRepoProvider;
    @Mock private ResumeContactExtractionRepository contactRepository;

    @Mock private ObjectProvider<com.hyrrapp.modules.application.repository.JobApplicationRepository> applicationRepoProvider;
    @Mock private com.hyrrapp.modules.application.repository.JobApplicationRepository applicationRepository;

    private ResumeFingerprintService fingerprintService;
    private ResumeDuplicateDetectionServiceImpl duplicateService;

    private User candidate1;
    private User candidate2;
    private User adminUser;
    private UserPrincipal candidate1Principal;
    private UserPrincipal adminPrincipal;

    @BeforeEach
    void setUp() {
        fingerprintService = new ResumeFingerprintServiceImpl();

        duplicateService = new ResumeDuplicateDetectionServiceImpl(
                duplicateCaseRepository,
                auditRepository,
                userDocumentRepository,
                resumeVersionRepository,
                extractionResultRepository,
                userRepository,
                userProfileRepository,
                userSkillRepository,
                userExperienceRepository,
                userEducationRepository,
                fingerprintService,
                securityValidator,
                contactRepoProvider,
                applicationRepoProvider
        );

        candidate1 = User.builder()
                .id(101L)
                .email("alex.smith@example.com")
                .firstName("Alex")
                .lastName("Smith")
                .name("Alex Smith")
                .phone("+15551234567")
                .role(Role.USER)
                .active(true)
                .build();
        candidate1Principal = UserPrincipal.create(candidate1);

        candidate2 = User.builder()
                .id(102L)
                .email("alexander.smith@example.com")
                .firstName("Alexander")
                .lastName("Smith")
                .name("Alexander Smith")
                .phone("+15551234567")
                .role(Role.USER)
                .active(true)
                .build();

        adminUser = User.builder()
                .id(999L)
                .email("admin@hyrrapp.com")
                .name("System Admin")
                .role(Role.ADMIN)
                .active(true)
                .build();
        adminPrincipal = UserPrincipal.create(adminUser);
    }

    @Test
    @DisplayName("evaluateDocumentDuplicate: Detects exact document duplicate across distinct candidates and creates case")
    void evaluateDocumentDuplicate_ExactMatchAcrossDistinctCandidates() {
        String testChecksum = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

        UserDocument doc1 = UserDocument.builder()
                .id(1L)
                .userId(101L)
                .user(candidate1)
                .originalFilename("Alex_Resume_2026.pdf")
                .fileChecksum(testChecksum)
                .build();

        UserDocument existingDoc2 = UserDocument.builder()
                .id(2L)
                .userId(102L)
                .user(candidate2)
                .originalFilename("Smith_Resume.pdf")
                .fileChecksum(testChecksum)
                .build();

        when(userDocumentRepository.findById(1L)).thenReturn(Optional.of(doc1));
        when(userDocumentRepository.findByFileChecksum(testChecksum)).thenReturn(List.of(doc1, existingDoc2));

        DuplicateDetectionCaseEntity savedCase = DuplicateDetectionCaseEntity.builder()
                .id(501L)
                .category(DuplicateCategory.EXACT_DOCUMENT)
                .confidenceLevel(DuplicateConfidenceLevel.EXACT_MATCH)
                .confidenceScore(1.0)
                .build();
        when(duplicateCaseRepository.save(any())).thenReturn(savedCase);

        DuplicateDetectionResultDto result = duplicateService.evaluateDocumentDuplicate(candidate1Principal, 1L);

        assertThat(result.isDuplicateDetected()).isTrue();
        assertThat(result.getCategory()).isEqualTo(DuplicateCategory.EXACT_DOCUMENT);
        assertThat(result.getConfidenceLevel()).isEqualTo(DuplicateConfidenceLevel.EXACT_MATCH);
        assertThat(result.getConfidenceScore()).isEqualTo(1.0);
        assertThat(result.isSameCandidateAccount()).isFalse();
        assertThat(result.getMatchedDocumentId()).isEqualTo(2L);
        assertThat(result.getMatchedCandidateId()).isEqualTo(102L);
        assertThat(result.getCaseId()).isEqualTo(501L);
        assertThat(result.getMatchRationale()).contains("Exact binary file match");
    }

    @Test
    @DisplayName("evaluateDocumentDuplicate: Identifies same-candidate re-upload as related version")
    void evaluateDocumentDuplicate_SameCandidateIdenticalFile() {
        String testChecksum = "a1b2c3d4e5f67890123456789012345678901234567890123456789012345678";

        UserDocument currentDoc = UserDocument.builder()
                .id(10L)
                .userId(101L)
                .user(candidate1)
                .originalFilename("Resume_v2.pdf")
                .fileChecksum(testChecksum)
                .build();

        UserDocument previousDoc = UserDocument.builder()
                .id(5L)
                .userId(101L)
                .user(candidate1)
                .originalFilename("Resume_v1.pdf")
                .fileChecksum(testChecksum)
                .build();

        when(userDocumentRepository.findById(10L)).thenReturn(Optional.of(currentDoc));
        when(userDocumentRepository.findByFileChecksum(testChecksum)).thenReturn(List.of(currentDoc, previousDoc));

        DuplicateDetectionResultDto result = duplicateService.evaluateDocumentDuplicate(candidate1Principal, 10L);

        assertThat(result.isDuplicateDetected()).isTrue();
        assertThat(result.getCategory()).isEqualTo(DuplicateCategory.RELATED_RESUME_VERSION);
        assertThat(result.getConfidenceLevel()).isEqualTo(DuplicateConfidenceLevel.EXACT_MATCH);
        assertThat(result.isSameCandidateAccount()).isTrue();
        assertThat(result.getMatchedDocumentId()).isEqualTo(5L);
        verify(duplicateCaseRepository, never()).save(any());
    }

    @Test
    @DisplayName("evaluateDocumentDuplicate: Identifies potential duplicate candidate via verified email match")
    void evaluateDocumentDuplicate_VerifiedEmailMatch() {
        String uniqueChecksum = "9999999999999999999999999999999999999999999999999999999999999999";

        UserDocument doc = UserDocument.builder()
                .id(20L)
                .userId(101L)
                .user(candidate1)
                .originalFilename("Resume_New.pdf")
                .fileChecksum(uniqueChecksum)
                .build();

        when(userDocumentRepository.findById(20L)).thenReturn(Optional.of(doc));
        when(userDocumentRepository.findByFileChecksum(uniqueChecksum)).thenReturn(List.of(doc));

        // Mock Contact Extraction returning candidate2's email
        when(contactRepoProvider.getIfAvailable()).thenReturn(contactRepository);
        ResumeContactExtractionEntity contact = ResumeContactExtractionEntity.builder()
                .primaryEmail("alexander.smith@example.com")
                .build();
        when(contactRepository.findByDocumentId(20L)).thenReturn(Optional.of(contact));
        when(userRepository.findByEmail("alexander.smith@example.com")).thenReturn(Optional.of(candidate2));

        DuplicateDetectionCaseEntity savedCase = DuplicateDetectionCaseEntity.builder()
                .id(502L)
                .category(DuplicateCategory.POTENTIAL_CANDIDATE)
                .confidenceLevel(DuplicateConfidenceLevel.STRONG_DUPLICATE)
                .confidenceScore(0.92)
                .build();
        when(duplicateCaseRepository.save(any())).thenReturn(savedCase);

        DuplicateDetectionResultDto result = duplicateService.evaluateDocumentDuplicate(candidate1Principal, 20L);

        assertThat(result.isDuplicateDetected()).isTrue();
        assertThat(result.getCategory()).isEqualTo(DuplicateCategory.POTENTIAL_CANDIDATE);
        assertThat(result.getConfidenceLevel()).isEqualTo(DuplicateConfidenceLevel.STRONG_DUPLICATE);
        assertThat(result.getMatchedCandidateId()).isEqualTo(102L);
        assertThat(result.getMatchRationale()).contains("alexander.smith@example.com");
    }

    @Test
    @DisplayName("preUploadCheck: Correctly guides candidate when identical document exists in own account")
    void preUploadCheck_ExistingDocInOwnAccount() {
        String checksum = "abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890";
        UserDocument ownDoc = UserDocument.builder()
                .id(77L)
                .userId(101L)
                .originalFilename("MyExistingResume.pdf")
                .fileChecksum(checksum)
                .build();

        when(userDocumentRepository.findByUserIdAndCategoryAndFileChecksumAndActiveTrue(101L, "RESUME", checksum))
                .thenReturn(Optional.of(ownDoc));

        CandidatePreUploadCheckRequest request = CandidatePreUploadCheckRequest.builder()
                .fileChecksum(checksum)
                .filename("MyExistingResume.pdf")
                .fileSize(102400L)
                .build();

        CandidatePreUploadCheckResponse response = duplicateService.preUploadCheck(candidate1Principal, request);

        assertThat(response.isDuplicateInOwnAccount()).isTrue();
        assertThat(response.getExistingDocumentId()).isEqualTo(77L);
        assertThat(response.getExistingFilename()).isEqualTo("MyExistingResume.pdf");
        assertThat(response.getSuggestedAction()).isEqualTo("REUSE_EXISTING");
        assertThat(response.getMessage()).contains("You already have an active resume with identical contents");
    }

    @Test
    @DisplayName("listCases: Returns paginated cases for authorized admin reviewer")
    void listCases_AuthorizedAdminReviewer() {
        DuplicateDetectionCaseEntity c1 = DuplicateDetectionCaseEntity.builder()
                .id(1L)
                .category(DuplicateCategory.EXACT_DOCUMENT)
                .confidenceLevel(DuplicateConfidenceLevel.EXACT_MATCH)
                .sourceCandidate(candidate1)
                .targetCandidate(candidate2)
                .matchRationale("Exact binary match")
                .reviewStatus(DuplicateReviewStatus.PENDING_REVIEW)
                .build();

        Page<DuplicateDetectionCaseEntity> mockPage = new PageImpl<>(List.of(c1));
        when(duplicateCaseRepository.searchCases(eq(DuplicateReviewStatus.PENDING_REVIEW), isNull(), isNull(), any()))
                .thenReturn(mockPage);

        Page<DuplicateCaseSummaryDto> page = duplicateService.listCases(
                adminPrincipal, DuplicateReviewStatus.PENDING_REVIEW, null, null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getId()).isEqualTo(1L);
        assertThat(page.getContent().get(0).getSourceCandidateName()).isEqualTo("Alex Smith");
    }

    @Test
    @DisplayName("reviewCase: Records authorized confirmation decision")
    void reviewCase_AuthorizedConfirmationDecision() {
        DuplicateDetectionCaseEntity c = DuplicateDetectionCaseEntity.builder()
                .id(100L)
                .category(DuplicateCategory.POTENTIAL_CANDIDATE)
                .confidenceLevel(DuplicateConfidenceLevel.STRONG_DUPLICATE)
                .reviewStatus(DuplicateReviewStatus.PENDING_REVIEW)
                .sourceCandidate(candidate1)
                .targetCandidate(candidate2)
                .build();

        when(duplicateCaseRepository.findById(100L)).thenReturn(Optional.of(c));
        when(userRepository.findById(999L)).thenReturn(Optional.of(adminUser));
        when(duplicateCaseRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        DuplicateReviewActionRequest request = DuplicateReviewActionRequest.builder()
                .action(DuplicateReviewStatus.CONFIRMED_DUPLICATE)
                .notes("Verified with candidate: both accounts belong to the same person.")
                .build();

        DuplicateCaseDetailDto detail = duplicateService.reviewCase(adminPrincipal, 100L, request);

        assertThat(detail.getReviewStatus()).isEqualTo(DuplicateReviewStatus.CONFIRMED_DUPLICATE);
        assertThat(detail.getReviewedByUserId()).isEqualTo(999L);
        assertThat(detail.getReviewNotes()).contains("Verified with candidate");
    }

    @Test
    @DisplayName("listCases: Rejects unauthorized candidate access")
    void listCases_UnauthorizedCandidateAccessForbidden() {
        assertThatThrownBy(() -> duplicateService.listCases(candidate1Principal, null, null, null, PageRequest.of(0, 10)))
                .isInstanceOf(AccessDeniedException.class);
    }
}

