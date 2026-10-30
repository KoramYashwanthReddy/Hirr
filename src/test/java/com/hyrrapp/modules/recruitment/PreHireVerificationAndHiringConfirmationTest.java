package com.hyrrapp.modules.recruitment;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.service.impl.PreHireVerificationAndConfirmationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 27: Pre-Hire Verification, Onboarding Prerequisites & Final Hiring Confirmation Tests")
class PreHireVerificationAndHiringConfirmationTest {

    @Mock
    private PreHireWorkflowRepository preHireWorkflowRepository;
    @Mock
    private PreHireVerificationCaseRepository verificationCaseRepository;
    @Mock
    private PreHireRequirementTemplateRepository requirementTemplateRepository;
    @Mock
    private PreHireEvidenceSubmissionRepository evidenceSubmissionRepository;
    @Mock
    private FinalHiringConfirmationRepository finalHiringConfirmationRepository;
    @Mock
    private JobOfferRepository jobOfferRepository;
    @Mock
    private JobApplicationRepository jobApplicationRepository;
    @Mock
    private ApplicationDocumentRepository applicationDocumentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CompanyMemberRepository companyMemberRepository;
    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock
    private ApplicationLifecycleEngine applicationLifecycleEngine;
    @Mock
    private ObjectProvider<NotificationService> notificationServiceProvider;
    @Mock
    private ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider;
    @Mock
    private NotificationService notificationService;
    @Mock
    private EmailCommunicationService emailCommunicationService;

    private PreHireVerificationAndConfirmationServiceImpl preHireService;

    private User recruiter;
    private User candidate;
    private JobApplication application;
    private JobOffer acceptedOffer;
    private PreHireWorkflow activeWorkflow;

    @BeforeEach
    void setUp() {
        when(notificationServiceProvider.getIfAvailable()).thenReturn(notificationService);
        when(emailCommunicationServiceProvider.getIfAvailable()).thenReturn(emailCommunicationService);

        preHireService = new PreHireVerificationAndConfirmationServiceImpl(
                preHireWorkflowRepository,
                verificationCaseRepository,
                requirementTemplateRepository,
                evidenceSubmissionRepository,
                finalHiringConfirmationRepository,
                jobOfferRepository,
                jobApplicationRepository,
                applicationDocumentRepository,
                userRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                applicationLifecycleEngine,
                notificationServiceProvider,
                emailCommunicationServiceProvider
        );

        recruiter = User.builder()
                .id(101L)
                .name("Sarah Recruiter")
                .email("recruiter@techcorp.com")
                .role(Role.RECRUITER)
                .build();

        candidate = User.builder()
                .id(202L)
                .name("Alex Candidate")
                .email("alex@candidate.com")
                .role(Role.USER)
                .build();

        application = JobApplication.builder()
                .id(501L)
                .companyId(10L)
                .user(candidate)
                .userId(candidate.getId())
                .status(ApplicationStatus.OFFER)
                .candidateNameSnapshot("Alex Candidate")
                .candidateEmailSnapshot("alex@candidate.com")
                .build();

        acceptedOffer = JobOffer.builder()
                .id(701L)
                .applicationId(501L)
                .companyId(10L)
                .candidateId(candidate.getId())
                .status(OfferStatus.ACCEPTED)
                .version(1L)
                .build();

        activeWorkflow = PreHireWorkflow.builder()
                .id(901L)
                .companyId(10L)
                .applicationId(501L)
                .candidateId(candidate.getId())
                .offerId(701L)
                .offerVersion(1)
                .status(PreHireWorkflowStatus.INITIATED)
                .readinessStatus(FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION)
                .totalCases(2)
                .verifiedCases(0)
                .waivedCases(0)
                .failedCases(0)
                .pendingCases(2)
                .targetStartDate(LocalDate.now().plusDays(14))
                .build();
    }

    // ─── 1. WORKFLOW CREATION & PRECONDITIONS ───

    @Nested
    @DisplayName("Workflow Creation & Preconditions")
    class WorkflowCreationTests {

        @Test
        @DisplayName("Rejects creation if user is a candidate account")
        void rejectsCreationForCandidateUser() {
            when(userRepository.findByEmail(candidate.getEmail())).thenReturn(Optional.of(candidate));

            PreHireWorkflowCreateRequest request = PreHireWorkflowCreateRequest.builder()
                    .applicationId(501L)
                    .build();

            assertThatThrownBy(() -> preHireService.createPreHireWorkflow(10L, request, candidate.getEmail()))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("candidate accounts cannot manage");
        }

        @Test
        @DisplayName("Rejects creation if application does not belong to specified company")
        void rejectsCrossTenantApplication() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            JobApplication otherCompanyApp = JobApplication.builder()
                    .id(501L)
                    .companyId(999L)
                    .build();
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(otherCompanyApp));

            PreHireWorkflowCreateRequest request = PreHireWorkflowCreateRequest.builder()
                    .applicationId(501L)
                    .build();

            assertThatThrownBy(() -> preHireService.createPreHireWorkflow(10L, request, recruiter.getEmail()))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to specified company");
        }

        @Test
        @DisplayName("Rejects creation if pre-hire workflow already exists for application")
        void rejectsDuplicateWorkflow() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(preHireWorkflowRepository.existsByApplicationId(501L)).thenReturn(true);

            PreHireWorkflowCreateRequest request = PreHireWorkflowCreateRequest.builder()
                    .applicationId(501L)
                    .build();

            assertThatThrownBy(() -> preHireService.createPreHireWorkflow(10L, request, recruiter.getEmail()))
                    .isInstanceOf(DuplicateResourceException.class)
                    .hasMessageContaining("already exists");
        }

        @Test
        @DisplayName("Rejects creation if job offer is not in ACCEPTED status")
        void rejectsCreationWithoutAcceptedOffer() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(preHireWorkflowRepository.existsByApplicationId(501L)).thenReturn(false);

            JobOffer draftOffer = JobOffer.builder()
                    .id(701L)
                    .status(OfferStatus.DRAFT)
                    .build();
            when(jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(501L))
                    .thenReturn(Optional.of(draftOffer));

            PreHireWorkflowCreateRequest request = PreHireWorkflowCreateRequest.builder()
                    .applicationId(501L)
                    .build();

            assertThatThrownBy(() -> preHireService.createPreHireWorkflow(10L, request, recruiter.getEmail()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("requires an ACCEPTED job offer");
        }

        @Test
        @DisplayName("Successfully creates pre-hire workflow with seeded default templates and notifies candidate")
        void successfullyCreatesWorkflow() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(jobApplicationRepository.findById(501L)).thenReturn(Optional.of(application));
            when(preHireWorkflowRepository.existsByApplicationId(501L)).thenReturn(false);
            when(jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(501L))
                    .thenReturn(Optional.of(acceptedOffer));
            when(requirementTemplateRepository.findActiveTemplatesForCompany(10L)).thenReturn(Collections.emptyList());
            when(requirementTemplateRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
            when(preHireWorkflowRepository.save(any(PreHireWorkflow.class))).thenAnswer(invocation -> {
                PreHireWorkflow w = invocation.getArgument(0);
                w.setId(901L);
                return w;
            });

            PreHireWorkflowCreateRequest request = PreHireWorkflowCreateRequest.builder()
                    .applicationId(501L)
                    .targetStartDate(LocalDate.now().plusDays(14))
                    .notes("Onboarding priority high")
                    .build();

            PreHireWorkflowDto result = preHireService.createPreHireWorkflow(10L, request, recruiter.getEmail());

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(901L);
            assertThat(result.getApplicationId()).isEqualTo(501L);
            assertThat(result.getCandidateId()).isEqualTo(candidate.getId());
            assertThat(result.getStatus()).isEqualTo(PreHireWorkflowStatus.INITIATED);
            assertThat(result.getTotalCases()).isEqualTo(6);

            verify(notificationService).createNotification(argThat(cmd ->
                    cmd.getUserId().equals(candidate.getId()) &&
                    cmd.getType() == NotificationType.PRE_HIRE_VERIFICATION_INITIATED
            ));
        }
    }

    // ─── 2. EVIDENCE SUBMISSION & REVIEW ───

    @Nested
    @DisplayName("Evidence Submission & Review Lifecycle")
    class EvidenceSubmissionAndReviewTests {

        private PreHireVerificationCase verificationCase;

        @BeforeEach
        void initCase() {
            verificationCase = PreHireVerificationCase.builder()
                    .id(801L)
                    .workflow(activeWorkflow)
                    .companyId(10L)
                    .requirementKey("ID_GOVT_PHOTO")
                    .requirementName("Government Photo ID")
                    .category(PreHireRequirementCategory.IDENTITY)
                    .isMandatory(true)
                    .evidenceRequired(true)
                    .status(VerificationCaseStatus.AWAITING_CANDIDATE_INFO)
                    .isWaived(false)
                    .build();
        }

        @Test
        @DisplayName("Rejects evidence submission if case does not belong to authenticated candidate")
        void rejectsSubmissionForWrongCandidate() {
            when(userRepository.findByEmail("other@candidate.com")).thenReturn(Optional.of(
                    User.builder().id(999L).email("other@candidate.com").build()
            ));
            when(verificationCaseRepository.findById(801L)).thenReturn(Optional.of(verificationCase));

            PreHireEvidenceSubmissionRequest request = PreHireEvidenceSubmissionRequest.builder()
                    .documentName("passport.pdf")
                    .build();

            assertThatThrownBy(() -> preHireService.submitEvidence(801L, request, "other@candidate.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("does not belong to authenticated candidate");
        }

        @Test
        @DisplayName("Rejects evidence submission if case is already verified or waived")
        void rejectsSubmissionForFinalizedCase() {
            verificationCase.setStatus(VerificationCaseStatus.VERIFIED);
            when(userRepository.findByEmail(candidate.getEmail())).thenReturn(Optional.of(candidate));
            when(verificationCaseRepository.findById(801L)).thenReturn(Optional.of(verificationCase));

            PreHireEvidenceSubmissionRequest request = PreHireEvidenceSubmissionRequest.builder()
                    .documentName("passport.pdf")
                    .build();

            assertThatThrownBy(() -> preHireService.submitEvidence(801L, request, candidate.getEmail()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("already finalized");
        }

        @Test
        @DisplayName("Candidate successfully submits evidence and updates case to SUBMITTED")
        void successfullySubmitsEvidence() {
            when(userRepository.findByEmail(candidate.getEmail())).thenReturn(Optional.of(candidate));
            when(verificationCaseRepository.findById(801L)).thenReturn(Optional.of(verificationCase));
            when(evidenceSubmissionRepository.save(any(PreHireEvidenceSubmission.class))).thenAnswer(inv -> {
                PreHireEvidenceSubmission s = inv.getArgument(0);
                s.setId(1001L);
                return s;
            });
            when(verificationCaseRepository.save(any(PreHireVerificationCase.class))).thenAnswer(inv -> inv.getArgument(0));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(verificationCase));

            PreHireEvidenceSubmissionRequest request = PreHireEvidenceSubmissionRequest.builder()
                    .documentName("Alex_Passport.pdf")
                    .documentType("PASSPORT")
                    .candidateNotes("Valid until 2030")
                    .build();

            PreHireEvidenceSubmissionDto submissionDto = preHireService.submitEvidence(801L, request, candidate.getEmail());

            assertThat(submissionDto).isNotNull();
            assertThat(submissionDto.getDocumentName()).isEqualTo("Alex_Passport.pdf");
            assertThat(verificationCase.getStatus()).isEqualTo(VerificationCaseStatus.SUBMITTED);
        }

        @Test
        @DisplayName("Recruiter reviews verification case and marks it VERIFIED")
        void recruiterVerifiesCase() {
            verificationCase.setStatus(VerificationCaseStatus.SUBMITTED);
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(verificationCaseRepository.findByIdAndCompanyId(801L, 10L)).thenReturn(Optional.of(verificationCase));
            when(verificationCaseRepository.save(any(PreHireVerificationCase.class))).thenAnswer(inv -> inv.getArgument(0));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(verificationCase));

            VerificationCaseReviewRequest request = VerificationCaseReviewRequest.builder()
                    .status(VerificationCaseStatus.VERIFIED)
                    .reviewNotes("Passport matches candidate legal name and DOB")
                    .build();

            PreHireVerificationCaseDto result = preHireService.reviewVerificationCase(10L, 801L, request, recruiter.getEmail());

            assertThat(result).isNotNull();
            assertThat(result.getStatus()).isEqualTo(VerificationCaseStatus.VERIFIED);
            assertThat(result.getReviewerUserId()).isEqualTo(recruiter.getId());
            assertThat(result.getReviewNotes()).contains("Passport matches");

            verify(notificationService).createNotification(argThat(cmd ->
                    cmd.getUserId().equals(candidate.getId()) &&
                    cmd.getType() == NotificationType.PRE_HIRE_CASE_VERIFIED
            ));
        }

        @Test
        @DisplayName("Recruiter rejects case without failure reason throws BadRequestException")
        void reviewerFailsCaseWithoutReasonThrows() {
            verificationCase.setStatus(VerificationCaseStatus.SUBMITTED);
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(verificationCaseRepository.findByIdAndCompanyId(801L, 10L)).thenReturn(Optional.of(verificationCase));

            VerificationCaseReviewRequest request = VerificationCaseReviewRequest.builder()
                    .status(VerificationCaseStatus.FAILED)
                    .reviewNotes("Invalid ID")
                    .failureReason("") // Blank!
                    .build();

            assertThatThrownBy(() -> preHireService.reviewVerificationCase(10L, 801L, request, recruiter.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Failure reason is mandatory");
        }

        @Test
        @DisplayName("Recruiter requests additional info and triggers notification to candidate")
        void reviewerRequestsAdditionalInfo() {
            verificationCase.setStatus(VerificationCaseStatus.SUBMITTED);
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(verificationCaseRepository.findByIdAndCompanyId(801L, 10L)).thenReturn(Optional.of(verificationCase));
            when(verificationCaseRepository.save(any(PreHireVerificationCase.class))).thenAnswer(inv -> inv.getArgument(0));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(verificationCase));

            VerificationCaseReviewRequest request = VerificationCaseReviewRequest.builder()
                    .status(VerificationCaseStatus.ADDITIONAL_INFO_REQUIRED)
                    .reviewNotes("Image is blurry; please re-upload clear photo of passport info page")
                    .build();

            PreHireVerificationCaseDto result = preHireService.reviewVerificationCase(10L, 801L, request, recruiter.getEmail());

            assertThat(result.getStatus()).isEqualTo(VerificationCaseStatus.ADDITIONAL_INFO_REQUIRED);
            verify(notificationService).createNotification(argThat(cmd ->
                    cmd.getUserId().equals(candidate.getId()) &&
                    cmd.getType() == NotificationType.PRE_HIRE_ADDITIONAL_INFO_REQUIRED
            ));
        }
    }

    // ─── 3. WAIVER & READINESS EVALUATION ───

    @Nested
    @DisplayName("Waivers & Readiness Evaluation")
    class WaiverAndReadinessTests {

        private PreHireVerificationCase case1;
        private PreHireVerificationCase case2;
        private PreHireVerificationCase optionalCase;

        @BeforeEach
        void initCases() {
            case1 = PreHireVerificationCase.builder()
                    .id(801L)
                    .workflow(activeWorkflow)
                    .companyId(10L)
                    .requirementKey("ID_GOVT_PHOTO")
                    .requirementName("Government Photo ID")
                    .isMandatory(true)
                    .status(VerificationCaseStatus.AWAITING_CANDIDATE_INFO)
                    .build();

            case2 = PreHireVerificationCase.builder()
                    .id(802L)
                    .workflow(activeWorkflow)
                    .companyId(10L)
                    .requirementKey("DEGREE_VERIF")
                    .requirementName("Degree Verification")
                    .isMandatory(true)
                    .status(VerificationCaseStatus.AWAITING_CANDIDATE_INFO)
                    .build();

            optionalCase = PreHireVerificationCase.builder()
                    .id(803L)
                    .workflow(activeWorkflow)
                    .companyId(10L)
                    .requirementKey("PROFESSIONAL_REFERENCE")
                    .requirementName("Professional References")
                    .isMandatory(false)
                    .status(VerificationCaseStatus.AWAITING_CANDIDATE_INFO)
                    .build();
        }

        @Test
        @DisplayName("Waives verification case with explicit reason and audit attribution")
        void successfullyWaivesCase() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(verificationCaseRepository.findByIdAndCompanyId(802L, 10L)).thenReturn(Optional.of(case2));
            when(verificationCaseRepository.save(any(PreHireVerificationCase.class))).thenAnswer(inv -> inv.getArgument(0));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(case1, case2, optionalCase));

            VerificationCaseWaiverRequest waiverRequest = VerificationCaseWaiverRequest.builder()
                    .waiverReason("Waived based on 10+ years executive industry standing per VP approval")
                    .build();

            PreHireVerificationCaseDto result = preHireService.waiveVerificationCase(10L, 802L, waiverRequest, recruiter.getEmail());

            assertThat(result.getIsWaived()).isTrue();
            assertThat(result.getStatus()).isEqualTo(VerificationCaseStatus.WAIVED);
            assertThat(result.getWaiverReason()).contains("executive industry standing");
            assertThat(result.getWaivedByUserId()).isEqualTo(recruiter.getId());
        }

        @Test
        @DisplayName("Readiness evaluation detects pending submission and blocks confirmation")
        void readinessBlocksWhenMandatoryAwaitingSubmission() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(case1, case2, optionalCase));

            PreHireReadinessEvaluationDto evaluation = preHireService.evaluateReadiness(10L, 901L, recruiter.getEmail());

            assertThat(evaluation.getIsReadyForFinalConfirmation()).isFalse();
            assertThat(evaluation.getReadinessStatus()).isEqualTo(FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION);
            assertThat(evaluation.getBlockers()).isNotEmpty();
        }

        @Test
        @DisplayName("Readiness evaluation detects mandatory failure and sets status MANDATORY_CHECKS_FAILED")
        void readinessBlocksWhenMandatoryFailed() {
            case1.setStatus(VerificationCaseStatus.VERIFIED);
            case2.setStatus(VerificationCaseStatus.FAILED);
            case2.setFailureReason("Forged educational credential");

            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(case1, case2, optionalCase));

            PreHireReadinessEvaluationDto evaluation = preHireService.evaluateReadiness(10L, 901L, recruiter.getEmail());

            assertThat(evaluation.getIsReadyForFinalConfirmation()).isFalse();
            assertThat(evaluation.getReadinessStatus()).isEqualTo(FinalHiringReadinessStatus.MANDATORY_CHECKS_FAILED);
            assertThat(evaluation.getBlockers()).anyMatch(b -> b.contains("Forged educational credential"));
        }

        @Test
        @DisplayName("Readiness succeeds (isReady=true) when all mandatory checks are VERIFIED or WAIVED, even if optional is pending")
        void readinessSucceedsWhenMandatorySatisfied() {
            case1.setStatus(VerificationCaseStatus.VERIFIED);
            case2.setStatus(VerificationCaseStatus.WAIVED);
            case2.setIsWaived(true);
            // optionalCase is still AWAITING_CANDIDATE_INFO

            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(case1, case2, optionalCase));

            PreHireReadinessEvaluationDto evaluation = preHireService.evaluateReadiness(10L, 901L, recruiter.getEmail());

            assertThat(evaluation.getIsReadyForFinalConfirmation()).isTrue();
            assertThat(evaluation.getReadinessStatus()).isEqualTo(FinalHiringReadinessStatus.READY_FOR_FINAL_CONFIRMATION);
            assertThat(evaluation.getMandatoryCases()).isEqualTo(2);
            assertThat(evaluation.getVerifiedMandatoryCases()).isEqualTo(1);
            assertThat(evaluation.getWaivedMandatoryCases()).isEqualTo(1);
            assertThat(evaluation.getBlockers()).isEmpty();
        }
    }

    // ─── 4. FINAL HIRING CONFIRMATION & LIFECYCLE TRANSITION ───

    @Nested
    @DisplayName("Final Hiring Confirmation & Lifecycle Integration")
    class FinalConfirmationTests {

        private PreHireVerificationCase verifiedCase;

        @BeforeEach
        void initCase() {
            verifiedCase = PreHireVerificationCase.builder()
                    .id(801L)
                    .workflow(activeWorkflow)
                    .companyId(10L)
                    .requirementKey("ID_GOVT_PHOTO")
                    .requirementName("Government Photo ID")
                    .isMandatory(true)
                    .status(VerificationCaseStatus.VERIFIED)
                    .build();
        }

        @Test
        @DisplayName("Blocks final hiring confirmation if readiness evaluation fails")
        void blocksConfirmationWhenNotReady() {
            verifiedCase.setStatus(VerificationCaseStatus.AWAITING_CANDIDATE_INFO);
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(verifiedCase));

            FinalHiringConfirmationRequest request = FinalHiringConfirmationRequest.builder()
                    .confirmationNotes("Confirming candidate")
                    .build();

            assertThatThrownBy(() -> preHireService.confirmFinalHiring(10L, 901L, request, recruiter.getEmail()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot confirm final hiring");
        }

        @Test
        @DisplayName("Blocks final hiring confirmation if job offer is not accepted")
        void blocksConfirmationWhenOfferNotAccepted() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(verifiedCase));

            JobOffer rescindedOffer = JobOffer.builder()
                    .id(701L)
                    .status(OfferStatus.WITHDRAWN)
                    .build();
            when(jobOfferRepository.findById(701L)).thenReturn(Optional.of(rescindedOffer));

            FinalHiringConfirmationRequest request = FinalHiringConfirmationRequest.builder()
                    .confirmationNotes("Confirming candidate")
                    .build();

            assertThatThrownBy(() -> preHireService.confirmFinalHiring(10L, 901L, request, recruiter.getEmail()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("requires an ACCEPTED job offer");
        }

        @Test
        @DisplayName("Successfully confirms final hiring, triggers Module 14 HIRED transition and records durable confirmation")
        void successfullyConfirmsFinalHiring() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));
            when(verificationCaseRepository.findByWorkflowId(901L)).thenReturn(List.of(verifiedCase));
            when(jobOfferRepository.findById(701L)).thenReturn(Optional.of(acceptedOffer));
            when(finalHiringConfirmationRepository.save(any(FinalHiringConfirmation.class))).thenAnswer(inv -> {
                FinalHiringConfirmation c = inv.getArgument(0);
                c.setId(1101L);
                return c;
            });
            when(companyMemberRepository.findByUserId(recruiter.getId())).thenReturn(List.of(
                    CompanyMember.builder()
                            .role(CompanyRole.COMPANY_ADMIN)
                            .status(CompanyMemberStatus.ACTIVE)
                            .company(com.hyrrapp.modules.superadmin.entity.Company.builder().id(10L).build())
                            .build()
            ));

            FinalHiringConfirmationRequest request = FinalHiringConfirmationRequest.builder()
                    .confirmationNotes("Onboarding and background checks verified successfully. Welcome!")
                    .idempotencyKey("KEY-CONFIRM-901")
                    .build();

            FinalHiringConfirmationDto confirmation = preHireService.confirmFinalHiring(10L, 901L, request, recruiter.getEmail());

            assertThat(confirmation).isNotNull();
            assertThat(confirmation.getId()).isEqualTo(1101L);
            assertThat(confirmation.getWorkflowId()).isEqualTo(901L);
            assertThat(confirmation.getDownstreamHandoffStatus()).isEqualTo("COMPLETED");

            // Verify canonical Module 14 status transition to HIRED
            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(captor.capture());
            assertThat(captor.getValue().getTargetStatus()).isEqualTo(ApplicationStatus.HIRED);
            assertThat(captor.getValue().getApplicationId()).isEqualTo(501L);

            // Verify workflow state updated
            assertThat(activeWorkflow.getStatus()).isEqualTo(PreHireWorkflowStatus.CONFIRMED);
            assertThat(activeWorkflow.getConfirmedAt()).isNotNull();

            // Verify notification dispatched
            verify(notificationService).createNotification(argThat(cmd ->
                    cmd.getUserId().equals(candidate.getId()) &&
                    cmd.getType() == NotificationType.FINAL_HIRING_CONFIRMED
            ));
        }

        @Test
        @DisplayName("Idempotent replay returns existing confirmation when idempotencyKey matches")
        void idempotentReplayReturnsExisting() {
            when(userRepository.findByEmail(recruiter.getEmail())).thenReturn(Optional.of(recruiter));
            when(preHireWorkflowRepository.findByIdAndCompanyId(901L, 10L)).thenReturn(Optional.of(activeWorkflow));

            FinalHiringConfirmation existingConf = FinalHiringConfirmation.builder()
                    .id(1101L)
                    .workflowId(901L)
                    .applicationId(501L)
                    .candidateId(candidate.getId())
                    .companyId(10L)
                    .offerId(701L)
                    .offerVersion(1)
                    .idempotencyKey("KEY-CONFIRM-901")
                    .confirmedByUserId(recruiter.getId())
                    .confirmedAt(LocalDateTime.now())
                    .downstreamHandoffStatus("COMPLETED")
                    .build();

            when(finalHiringConfirmationRepository.findByIdempotencyKey("KEY-CONFIRM-901"))
                    .thenReturn(Optional.of(existingConf));

            FinalHiringConfirmationRequest request = FinalHiringConfirmationRequest.builder()
                    .idempotencyKey("KEY-CONFIRM-901")
                    .build();

            FinalHiringConfirmationDto confirmation = preHireService.confirmFinalHiring(10L, 901L, request, recruiter.getEmail());

            assertThat(confirmation).isNotNull();
            assertThat(confirmation.getId()).isEqualTo(1101L);
            // Verify applicationLifecycleEngine transition was NOT called again!
            verify(applicationLifecycleEngine, never()).executeTransition(any());
        }
    }
}

