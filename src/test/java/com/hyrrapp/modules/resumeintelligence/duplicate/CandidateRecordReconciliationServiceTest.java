package com.hyrrapp.modules.resumeintelligence.duplicate;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.CandidateReconciliationRequest;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.CandidateReconciliationResultDto;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.CandidateReconciliationAuditEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.DuplicateDetectionCaseEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.CandidateReconciliationAuditRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.DuplicateDetectionCaseRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.impl.CandidateRecordReconciliationServiceImpl;
import com.hyrrapp.modules.user.entity.*;
import com.hyrrapp.modules.user.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 23: Candidate Record Reconciliation Service Tests")
class CandidateRecordReconciliationServiceTest {

    @Mock private DuplicateDetectionCaseRepository duplicateCaseRepository;
    @Mock private CandidateReconciliationAuditRepository auditRepository;
    @Mock private UserRepository userRepository;
    @Mock private UserDocumentRepository userDocumentRepository;
    @Mock private UserSkillRepository userSkillRepository;
    @Mock private UserExperienceRepository userExperienceRepository;
    @Mock private UserEducationRepository userEducationRepository;

    @Mock private ObjectProvider<JobApplicationRepository> applicationRepoProvider;
    @Mock private JobApplicationRepository applicationRepository;

    private CandidateRecordReconciliationServiceImpl reconciliationService;

    private User canonicalCandidate;
    private User mergedCandidate;
    private User adminUser;
    private UserPrincipal adminPrincipal;
    private UserPrincipal candidatePrincipal;

    @BeforeEach
    void setUp() {
        reconciliationService = new CandidateRecordReconciliationServiceImpl(
                duplicateCaseRepository,
                auditRepository,
                userRepository,
                userDocumentRepository,
                userSkillRepository,
                userExperienceRepository,
                userEducationRepository,
                applicationRepoProvider
        );

        canonicalCandidate = User.builder()
                .id(101L)
                .name("Jane Doe")
                .email("jane.doe@example.com")
                .role(Role.USER)
                .active(true)
                .deleted(false)
                .build();

        mergedCandidate = User.builder()
                .id(102L)
                .name("J. Doe")
                .email("jane.d@example.com")
                .role(Role.USER)
                .active(true)
                .deleted(false)
                .build();

        adminUser = User.builder()
                .id(999L)
                .name("Admin User")
                .role(Role.ADMIN)
                .active(true)
                .build();
        adminPrincipal = UserPrincipal.create(adminUser);
        candidatePrincipal = UserPrincipal.create(canonicalCandidate);
    }

    @Test
    @DisplayName("reconcileCandidates: Safely reconciles candidate records and preserves recruitment history")
    void reconcileCandidates_SuccessfulReconciliation() {
        DuplicateDetectionCaseEntity caseEntity = DuplicateDetectionCaseEntity.builder()
                .id(301L)
                .reviewStatus(DuplicateReviewStatus.CONFIRMED_DUPLICATE)
                .reconciliationStatus(ReconciliationStatus.NOT_RECONCILED)
                .build();

        when(userRepository.findById(101L)).thenReturn(Optional.of(canonicalCandidate));
        when(userRepository.findById(102L)).thenReturn(Optional.of(mergedCandidate));
        when(userRepository.findById(999L)).thenReturn(Optional.of(adminUser));
        when(duplicateCaseRepository.findById(301L)).thenReturn(Optional.of(caseEntity));

        // Documents
        UserDocument doc = UserDocument.builder().id(11L).userId(102L).user(mergedCandidate).build();
        when(userDocumentRepository.findByUserIdOrderByCreatedAtDesc(102L)).thenReturn(List.of(doc));

        // Applications
        when(applicationRepoProvider.getIfAvailable()).thenReturn(applicationRepository);
        JobApplication app = JobApplication.builder().id(21L).userId(102L).user(mergedCandidate).build();
        when(applicationRepository.findByUserIdOrderByCreatedAtDesc(102L)).thenReturn(List.of(app));

        // Skills
        Skill s1 = Skill.builder().id(1L).name("Java").build();
        Skill s2 = Skill.builder().id(2L).name("Spring Boot").build();
        when(userSkillRepository.findByUserIdWithSkill(101L)).thenReturn(new ArrayList<>(List.of(
                UserSkill.builder().userId(101L).skill(s1).build()
        )));
        when(userSkillRepository.findByUserIdWithSkill(102L)).thenReturn(List.of(
                UserSkill.builder().userId(102L).skill(s2).proficiencyLevel("EXPERT").build()
        ));

        // Experience
        when(userExperienceRepository.findByUserIdOrderByStartYearDesc(102L)).thenReturn(List.of(
                UserExperience.builder().userId(102L).companyName("Alpha Corp").title("Architect").build()
        ));

        // Education
        when(userEducationRepository.findByUserIdOrderByStartYearDesc(102L)).thenReturn(List.of(
                UserEducation.builder().userId(102L).degree("B.Tech").school("University").build()
        ));

        CandidateReconciliationRequest request = CandidateReconciliationRequest.builder()
                .canonicalCandidateId(101L)
                .mergedCandidateId(102L)
                .notes("Verified with user: duplicate account consolidated into canonical profile.")
                .confirmAcknowledge(true)
                .reconcileDocuments(true)
                .reconcileApplications(true)
                .reconcileProfileData(true)
                .build();

        CandidateReconciliationResultDto result = reconciliationService.reconcileCandidates(adminPrincipal, 301L, request);

        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getStatus()).isEqualTo(ReconciliationStatus.RECONCILED_SUCCESS);
        assertThat(result.getCanonicalCandidateId()).isEqualTo(101L);
        assertThat(result.getMergedCandidateId()).isEqualTo(102L);
        assertThat(result.getReconciledDocumentsCount()).isEqualTo(1);
        assertThat(result.getReconciledApplicationsCount()).isEqualTo(1);
        assertThat(result.getReconciledSkillsCount()).isEqualTo(1);
        assertThat(result.getReconciledExperiencesCount()).isEqualTo(1);
        assertThat(result.getReconciledEducationsCount()).isEqualTo(1);

        // Verify merged candidate status updated
        assertThat(mergedCandidate.isActive()).isFalse();
        assertThat(mergedCandidate.isDeleted()).isTrue();
        assertThat(mergedCandidate.getStatus()).isEqualTo("MERGED_INTO_101");

        // Verify case updated
        assertThat(caseEntity.getReconciliationStatus()).isEqualTo(ReconciliationStatus.RECONCILED_SUCCESS);
        assertThat(caseEntity.getReviewStatus()).isEqualTo(DuplicateReviewStatus.RECONCILED);

        // Verify audit saved
        verify(auditRepository, atLeast(4)).save(any(CandidateReconciliationAuditEntity.class));
    }

    @Test
    @DisplayName("reconcileCandidates: Prohibits self-reconciliation")
    void reconcileCandidates_ProhibitsSelfReconciliation() {
        CandidateReconciliationRequest request = CandidateReconciliationRequest.builder()
                .canonicalCandidateId(101L)
                .mergedCandidateId(101L)
                .confirmAcknowledge(true)
                .build();

        assertThatThrownBy(() -> reconciliationService.reconcileCandidates(adminPrincipal, null, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Cannot reconcile candidate into themselves");
    }

    @Test
    @DisplayName("reconcileCandidates: Requires explicit confirmation acknowledgment")
    void reconcileCandidates_RequiresExplicitConfirmation() {
        CandidateReconciliationRequest request = CandidateReconciliationRequest.builder()
                .canonicalCandidateId(101L)
                .mergedCandidateId(102L)
                .confirmAcknowledge(false)
                .build();

        assertThatThrownBy(() -> reconciliationService.reconcileCandidates(adminPrincipal, null, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Explicit confirmation acknowledgment is required");
    }

    @Test
    @DisplayName("reconcileCandidates: Rejects already merged or deactivated candidate")
    void reconcileCandidates_RejectsAlreadyMergedCandidate() {
        mergedCandidate.setActive(false);
        mergedCandidate.setStatus("MERGED_INTO_99");
        mergedCandidate.setDeleted(true);

        when(userRepository.findById(101L)).thenReturn(Optional.of(canonicalCandidate));
        when(userRepository.findById(102L)).thenReturn(Optional.of(mergedCandidate));

        CandidateReconciliationRequest request = CandidateReconciliationRequest.builder()
                .canonicalCandidateId(101L)
                .mergedCandidateId(102L)
                .confirmAcknowledge(true)
                .build();

        assertThatThrownBy(() -> reconciliationService.reconcileCandidates(adminPrincipal, null, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already reconciled or deactivated");
    }

    @Test
    @DisplayName("reconcileCandidates: Rejects unauthorized candidate attempts")
    void reconcileCandidates_EnforcesRoleAuthorization() {
        CandidateReconciliationRequest request = CandidateReconciliationRequest.builder()
                .canonicalCandidateId(101L)
                .mergedCandidateId(102L)
                .confirmAcknowledge(true)
                .build();

        assertThatThrownBy(() -> reconciliationService.reconcileCandidates(candidatePrincipal, null, request))
                .isInstanceOf(AccessDeniedException.class);
    }
}

