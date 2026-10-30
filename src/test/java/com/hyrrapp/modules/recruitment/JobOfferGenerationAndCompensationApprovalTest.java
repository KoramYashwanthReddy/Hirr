package com.hyrrapp.modules.recruitment;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.ApplicationDocument;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.ApplicationDocumentRepository;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferActionRepository;
import com.hyrrapp.modules.recruitment.repository.JobOfferRepository;
import com.hyrrapp.modules.recruitment.service.CompensationRulesEngine;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import com.hyrrapp.modules.recruitment.service.OfferLetterPdfGenerator;
import com.hyrrapp.modules.recruitment.service.impl.CompensationRulesEngineImpl;
import com.hyrrapp.modules.recruitment.service.impl.JobOfferServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 25 — Job Offer Generation, Compensation Rules & Approval Management Tests")
class JobOfferGenerationAndCompensationApprovalTest {

    @Mock
    private JobOfferRepository jobOfferRepository;

    @Mock
    private JobOfferActionRepository jobOfferActionRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyMemberRepository companyMemberRepository;

    @Mock
    private CompanyAccessPolicyService companyAccessPolicyService;

    @Mock
    private HiringDecisionEngine hiringDecisionEngine;

    @Mock
    private ApplicationDocumentRepository applicationDocumentRepository;

    @Mock
    private ProfileDocumentStorageService documentStorageService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private SuperAdminAuditLogRepository auditLogRepository;

    private CompensationRulesEngine compensationRulesEngine;
    private OfferLetterPdfGenerator offerLetterPdfGenerator;
    private JobOfferServiceImpl jobOfferService;

    private final Long companyId = 100L;
    private final Long otherCompanyId = 200L;
    private final Long applicationId = 500L;
    private final Long jobId = 1000L;
    private final Long candidateId = 888L;
    private final Long decisionId = 777L;

    private User recruiterUser;
    private User approverUser;
    private User otherCompanyUser;
    private JobPosting testJob;
    private JobApplication testApplication;
    private HiringDecision testDecision;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        compensationRulesEngine = new CompensationRulesEngineImpl(jobPostingRepository);
        offerLetterPdfGenerator = new OfferLetterPdfGenerator();

        ObjectProvider<NotificationService> notifProvider = mock(ObjectProvider.class);
        lenient().when(notifProvider.getIfAvailable()).thenReturn(notificationService);

        ObjectProvider<SuperAdminAuditLogRepository> auditProvider = mock(ObjectProvider.class);
        lenient().when(auditProvider.getIfAvailable()).thenReturn(auditLogRepository);

        jobOfferService = new JobOfferServiceImpl(
                jobOfferRepository,
                jobOfferActionRepository,
                jobApplicationRepository,
                jobPostingRepository,
                companyRepository,
                userRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                hiringDecisionEngine,
                compensationRulesEngine,
                offerLetterPdfGenerator,
                applicationDocumentRepository,
                documentStorageService,
                notifProvider,
                auditProvider
        );

        recruiterUser = User.builder()
                .id(1L)
                .email("recruiter@example.com")
                .firstName("Rachel")
                .lastName("Recruiter")
                .role(Role.RECRUITER)
                .build();

        approverUser = User.builder()
                .id(2L)
                .email("approver@example.com")
                .firstName("Alice")
                .lastName("Admin")
                .role(Role.COMPANY_ADMIN)
                .build();

        otherCompanyUser = User.builder()
                .id(99L)
                .email("outsider@example.com")
                .firstName("Bob")
                .lastName("Outsider")
                .role(Role.RECRUITER)
                .build();

        testJob = JobPosting.builder()
                .id(jobId)
                .title("Staff Platform Engineer")
                .companyId(companyId)
                .company("Acme Corp")
                .salaryMin(BigDecimal.valueOf(140000))
                .salaryMax(BigDecimal.valueOf(180000))
                .currency("USD")
                .payPeriod("ANNUAL")
                .build();

        testApplication = JobApplication.builder()
                .id(applicationId)
                .jobId(jobId)
                .companyId(companyId)
                .userId(candidateId)
                .candidateNameSnapshot("John Candidate")
                .candidateEmailSnapshot("john@candidate.com")
                .status(ApplicationStatus.OFFER)
                .build();

        testDecision = HiringDecision.builder()
                .id(decisionId)
                .companyId(companyId)
                .applicationId(applicationId)
                .jobId(jobId)
                .decisionMakerId(1L)
                .decision(HiringDecisionStatus.APPROVED)
                .decisionType(HiringDecisionType.HIRE)
                .approvalStatus(ApprovalStatus.APPROVED)
                .workflowStatus(HiringDecisionWorkflowStatus.APPROVED)
                .isSuperseded(false)
                .build();
    }

    private void mockRecruiterUser() {
        lenient().when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));
        CompanyMember member = CompanyMember.builder()
                .user(recruiterUser)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .company(Company.builder().id(companyId).name("Acme Corp").build())
                .build();
        lenient().when(companyMemberRepository.findByUserId(recruiterUser.getId())).thenReturn(List.of(member));
    }

    private void mockApproverUser() {
        lenient().when(userRepository.findByEmail(approverUser.getEmail())).thenReturn(Optional.of(approverUser));
        CompanyMember member = CompanyMember.builder()
                .user(approverUser)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .company(Company.builder().id(companyId).name("Acme Corp").build())
                .build();
        lenient().when(companyMemberRepository.findByUserId(approverUser.getId())).thenReturn(List.of(member));
    }

    @Nested
    @DisplayName("1. Compensation Rules Engine Tests")
    class CompensationRulesTests {

        @Test
        @DisplayName("Should validate compensation package successfully within job salary range")
        void testValidateCompensation_WithinRange() {
            when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(testJob));

            CompensationValidationResult result = compensationRulesEngine.validateCompensation(
                    jobId,
                    BigDecimal.valueOf(160000),
                    "USD",
                    "ANNUAL",
                    BigDecimal.valueOf(20000),
                    BigDecimal.valueOf(15000)
            );

            assertThat(result.getIsValid()).isTrue();
            assertThat(result.getRequiresCompensationException()).isFalse();
            assertThat(result.getViolations()).isEmpty();
            assertThat(result.getTotalTargetCash()).isEqualByComparingTo("195000");
        }

        @Test
        @DisplayName("Should detect salary exceeding job maximum range and require compensation exception")
        void testValidateCompensation_ExceedsMaxRange() {
            when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(testJob));

            CompensationValidationResult result = compensationRulesEngine.validateCompensation(
                    jobId,
                    BigDecimal.valueOf(210000),
                    "USD",
                    "ANNUAL",
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
            );

            assertThat(result.getIsValid()).isFalse();
            assertThat(result.getRequiresCompensationException()).isTrue();
            assertThat(result.getViolations()).anyMatch(v -> v.contains("exceeds"));
        }

        @Test
        @DisplayName("Should reject compensation when base salary is zero or negative")
        void testValidateCompensation_ZeroSalary() {
            when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(testJob));

            CompensationValidationResult result = compensationRulesEngine.validateCompensation(
                    jobId,
                    BigDecimal.ZERO,
                    "USD",
                    "ANNUAL",
                    BigDecimal.ZERO,
                    BigDecimal.ZERO
            );

            assertThat(result.getIsValid()).isFalse();
            assertThat(result.getViolations()).anyMatch(v -> v.contains("greater than zero"));
        }
    }

    @Nested
    @DisplayName("2. Offer Creation & Eligibility Tests")
    class OfferCreationTests {

        @Test
        @DisplayName("Should block offer creation if application is not in OFFER status or decision is not approved")
        void testCreateOffer_BlockedIfNotEligible() {
            mockRecruiterUser();

            // HiringDecisionEngine returns ineligible
            OfferEligibilityResponse inelig = OfferEligibilityResponse.builder()
                    .applicationId(applicationId)
                    .isEligibleForOffer(false)
                    .ineligibilityReasons(List.of("Hiring decision has not been approved yet"))
                    .build();
            when(hiringDecisionEngine.getOfferEligibility(companyId, applicationId, recruiterUser.getEmail()))
                    .thenReturn(inelig);

            JobOfferCreateRequest request = JobOfferCreateRequest.builder()
                    .applicationId(applicationId)
                    .baseSalary(BigDecimal.valueOf(160000))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .build();

            assertThatThrownBy(() -> jobOfferService.createOfferDraft(companyId, request, recruiterUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("not eligible for offer");
        }

        @Test
        @DisplayName("Should successfully create a draft offer when eligible")
        void testCreateOffer_DraftSuccess() {
            mockRecruiterUser();
            when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(testApplication));

            OfferEligibilityResponse elig = OfferEligibilityResponse.builder()
                    .applicationId(applicationId)
                    .isEligibleForOffer(true)
                    .decisionId(decisionId)
                    .build();
            when(hiringDecisionEngine.getOfferEligibility(companyId, applicationId, recruiterUser.getEmail()))
                    .thenReturn(elig);

            when(jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId))
                    .thenReturn(Optional.empty());

            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(invocation -> {
                JobOffer o = invocation.getArgument(0);
                o.setId(10L);
                return o;
            });

            JobOfferCreateRequest request = JobOfferCreateRequest.builder()
                    .applicationId(applicationId)
                    .baseSalary(BigDecimal.valueOf(160000))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .signOnBonus(BigDecimal.valueOf(10000))
                    .benefitsSummary("Comprehensive Health, 401k match")
                    .proposedStartDate(LocalDateTime.now().plusWeeks(3))
                    .build();

            JobOfferDto draft = jobOfferService.createOfferDraft(companyId, request, recruiterUser.getEmail());

            assertThat(draft).isNotNull();
            assertThat(draft.getStatus()).isEqualTo(OfferStatus.DRAFT);
            assertThat(draft.getBaseSalary()).isEqualByComparingTo("160000");
            assertThat(draft.getTotalTargetCash()).isEqualByComparingTo("170000");

            verify(jobOfferActionRepository).save(argThat(action ->
                    action.getActionType() == JobOfferActionType.DRAFT_CREATED
                            && action.getActorId().equals(recruiterUser.getId())
            ));
        }

        @Test
        @DisplayName("Should require compensation exception justification when submitting offer out of salary range")
        void testSubmitOffer_OutRangeWithoutReason_Fails() {
            mockRecruiterUser();
            when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(testApplication));
            when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(testJob));

            OfferEligibilityResponse elig = OfferEligibilityResponse.builder()
                    .applicationId(applicationId)
                    .isEligibleForOffer(true)
                    .decisionId(decisionId)
                    .build();
            when(hiringDecisionEngine.getOfferEligibility(companyId, applicationId, recruiterUser.getEmail()))
                    .thenReturn(elig);

            // Submitting 220000 without compensation exception reason
            JobOfferCreateRequest request = JobOfferCreateRequest.builder()
                    .applicationId(applicationId)
                    .baseSalary(BigDecimal.valueOf(220000))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .build();

            assertThatThrownBy(() -> jobOfferService.submitOffer(companyId, request, recruiterUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("compensation exception reason is required");
        }
    }

    @Nested
    @DisplayName("3. Offer Approval & Separation of Duties Tests")
    class OfferApprovalTests {

        private JobOffer submittedOffer;

        @BeforeEach
        void initSubmittedOffer() {
            submittedOffer = JobOffer.builder()
                    .id(50L)
                    .applicationId(applicationId)
                    .jobId(jobId)
                    .companyId(companyId)
                    .candidateId(candidateId)
                    .decisionId(decisionId)
                    .status(OfferStatus.PENDING_APPROVAL)
                    .baseSalary(BigDecimal.valueOf(165000))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .createdByUserId(recruiterUser.getId())
                    .requiresApproval(true)
                    .isSuperseded(false)
                    .build();
        }

        @Test
        @DisplayName("Separation of Duties: Creator cannot approve their own offer (Anti-Self-Approval)")
        void testApproveOffer_CreatorCannotSelfApprove() {
            // Recruiter user attempts to approve their own offer
            when(userRepository.findByEmail(recruiterUser.getEmail())).thenReturn(Optional.of(recruiterUser));
            CompanyMember member = CompanyMember.builder()
                    .user(recruiterUser)
                    .role(CompanyRole.COMPANY_ADMIN) // even if they have admin role
                    .status(CompanyMemberStatus.ACTIVE)
                    .company(Company.builder().id(companyId).name("Acme Corp").build())
                    .build();
            when(companyMemberRepository.findByUserId(recruiterUser.getId())).thenReturn(List.of(member));

            when(jobOfferRepository.findById(50L)).thenReturn(Optional.of(submittedOffer));

            JobOfferApprovalRequest approvalRequest = JobOfferApprovalRequest.builder()
                    .approved(true)
                    .approvalNotes("Looks great!")
                    .build();

            assertThatThrownBy(() -> jobOfferService.approveOffer(companyId, 50L, approvalRequest, recruiterUser.getEmail()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Separation of duties violation");
        }

        @Test
        @DisplayName("Separation of Duties: Authorized company approver successfully approves offer")
        void testApproveOffer_AuthorizedApproverSuccess() {
            mockApproverUser();
            when(jobOfferRepository.findById(50L)).thenReturn(Optional.of(submittedOffer));
            when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(testApplication));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(i -> i.getArgument(0));

            JobOfferApprovalRequest approvalRequest = JobOfferApprovalRequest.builder()
                    .approved(true)
                    .approvalNotes("Approved by Finance and Talent VP")
                    .build();

            JobOfferDto approved = jobOfferService.approveOffer(companyId, 50L, approvalRequest, approverUser.getEmail());

            assertThat(approved.getStatus()).isEqualTo(OfferStatus.APPROVED);
            assertThat(approved.getApproverId()).isEqualTo(approverUser.getId());
            assertThat(approved.getApprovalNotes()).isEqualTo("Approved by Finance and Talent VP");
            assertThat(approved.getApprovedAt()).isNotNull();

            verify(jobOfferActionRepository).save(argThat(action ->
                    action.getActionType() == JobOfferActionType.APPROVED
                            && action.getActorId().equals(approverUser.getId())
            ));
        }

        @Test
        @DisplayName("Should successfully return offer for revision")
        void testReturnOfferForRevision() {
            mockApproverUser();
            when(jobOfferRepository.findById(50L)).thenReturn(Optional.of(submittedOffer));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(i -> i.getArgument(0));

            JobOfferDto result = jobOfferService.returnForRevision(
                    companyId, 50L, "Base salary too high, adjust to 155k", approverUser.getEmail());

            assertThat(result.getStatus()).isEqualTo(OfferStatus.RETURNED_FOR_REVISION);

            verify(jobOfferActionRepository).save(argThat(action ->
                    action.getActionType() == JobOfferActionType.RETURNED_FOR_REVISION
                            && action.getNotes().contains("adjust to 155k")
            ));
        }
    }

    @Nested
    @DisplayName("4. Offer Versioning & Supersession Tests")
    class OfferVersioningTests {

        @Test
        @DisplayName("Should properly supersede existing offer with forward and backward lineage pointers")
        void testSupersedeOffer() {
            mockRecruiterUser();

            JobOffer existingOffer = JobOffer.builder()
                    .id(60L)
                    .applicationId(applicationId)
                    .jobId(jobId)
                    .companyId(companyId)
                    .candidateId(candidateId)
                    .decisionId(decisionId)
                    .status(OfferStatus.RETURNED_FOR_REVISION)
                    .baseSalary(BigDecimal.valueOf(175000))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .createdByUserId(recruiterUser.getId())
                    .isSuperseded(false)
                    .build();

            when(jobOfferRepository.findById(60L)).thenReturn(Optional.of(existingOffer));
            when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(testApplication));
            when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(testJob));

            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(invocation -> {
                JobOffer o = invocation.getArgument(0);
                if (o.getId() == null) {
                    o.setId(70L);
                }
                return o;
            });

            JobOfferCreateRequest reviseRequest = JobOfferCreateRequest.builder()
                    .applicationId(applicationId)
                    .baseSalary(BigDecimal.valueOf(160000))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .build();

            JobOfferDto newOfferDto = jobOfferService.supersedeOffer(companyId, 60L, reviseRequest, recruiterUser.getEmail());

            assertThat(newOfferDto).isNotNull();
            assertThat(newOfferDto.getSupersededOfferId()).isEqualTo(60L);

            // Verify old offer was marked superseded
            assertThat(existingOffer.getIsSuperseded()).isTrue();
            assertThat(existingOffer.getStatus()).isEqualTo(OfferStatus.SUPERSEDED);
            assertThat(existingOffer.getSupersededById()).isEqualTo(70L);

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.SUPERSEDED && a.getOfferId().equals(60L)
            ));
        }
    }

    @Nested
    @DisplayName("5. Offer Document PDF Generation & Security Tests")
    class OfferDocumentTests {

        @Test
        @DisplayName("Should generate valid PDF-1.4 offer document and store with OFFER_DOCUMENT category")
        void testGenerateOfferDocument() {
            mockRecruiterUser();

            JobOffer approvedOffer = JobOffer.builder()
                    .id(80L)
                    .applicationId(applicationId)
                    .jobId(jobId)
                    .companyId(companyId)
                    .candidateId(candidateId)
                    .decisionId(decisionId)
                    .status(OfferStatus.APPROVED)
                    .baseSalary(BigDecimal.valueOf(165000))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .signOnBonus(BigDecimal.valueOf(10000))
                    .variableCompensation(BigDecimal.valueOf(15000))
                    .equityGrantDetails("1,000 RSUs vesting over 4 years")
                    .benefitsSummary("Full medical, dental, vision, 401(k)")
                    .specialConditions("Standard background verification")
                    .proposedStartDate(LocalDateTime.now().plusMonths(1))
                    .expirationDate(LocalDateTime.now().plusDays(14))
                    .createdByUserId(recruiterUser.getId())
                    .isSuperseded(false)
                    .build();

            when(jobOfferRepository.findById(80L)).thenReturn(Optional.of(approvedOffer));
            when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(testApplication));
            when(jobPostingRepository.findById(jobId)).thenReturn(Optional.of(testJob));
            when(companyRepository.findById(companyId)).thenReturn(Optional.of(Company.builder().id(companyId).name("Acme Corp").build()));

            when(documentStorageService.storeDocument(any(), any(), any())).thenReturn("storage/offers/offer_80.pdf");

            when(applicationDocumentRepository.save(any(ApplicationDocument.class))).thenAnswer(i -> {
                ApplicationDocument doc = i.getArgument(0);
                doc.setId(999L);
                return doc;
            });
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(i -> i.getArgument(0));

            JobOfferDto updated = jobOfferService.generateOfferDocument(companyId, 80L, recruiterUser.getEmail());

            assertThat(updated.getOfferLetterDocumentId()).isEqualTo(999L);

            ArgumentCaptor<byte[]> bytesCaptor = ArgumentCaptor.forClass(byte[].class);
            verify(documentStorageService).storeDocument(eq(candidateId), eq("Offer_Letter_App_500_Offer_80.pdf"), bytesCaptor.capture());

            byte[] pdf = bytesCaptor.getValue();
            assertThat(new String(pdf, 0, 8, StandardCharsets.US_ASCII)).startsWith("%PDF-1.4");
            assertThat(new String(pdf, StandardCharsets.ISO_8859_1)).contains("%%EOF");

            verify(applicationDocumentRepository).save(argThat(doc ->
                    doc.getDocumentCategory() == RecruitmentDocumentCategory.OFFER_DOCUMENT
                            && doc.getApplicationId().equals(applicationId)
            ));
        }
    }

    @Nested
    @DisplayName("6. Module 26 Delivery Eligibility Contract Tests")
    class Module26DeliveryEligibilityTests {

        @Test
        @DisplayName("Should report ineligible when offer is in DRAFT status and missing document")
        void testDeliveryEligibility_DraftOffer() {
            mockRecruiterUser();

            JobOffer draftOffer = JobOffer.builder()
                    .id(90L)
                    .applicationId(applicationId)
                    .companyId(companyId)
                    .status(OfferStatus.DRAFT)
                    .isSuperseded(false)
                    .offerLetterDocumentId(null)
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(90L, companyId)).thenReturn(Optional.of(draftOffer));

            OfferDeliveryEligibilityResponse response = jobOfferService.getDeliveryEligibility(companyId, 90L, recruiterUser.getEmail());

            assertThat(response.getIsEligibleForDelivery()).isFalse();
            assertThat(response.getIneligibilityReasons()).anyMatch(b -> b.contains("must be APPROVED"));
            assertThat(response.getIneligibilityReasons()).anyMatch(b -> b.contains("document has not been generated"));
        }

        @Test
        @DisplayName("Should report eligible when offer is APPROVED, not superseded, with document generated")
        void testDeliveryEligibility_ApprovedWithDocument() {
            mockRecruiterUser();

            JobOffer approvedOffer = JobOffer.builder()
                    .id(91L)
                    .applicationId(applicationId)
                    .companyId(companyId)
                    .status(OfferStatus.APPROVED)
                    .isSuperseded(false)
                    .offerLetterDocumentId(999L)
                    .expirationDate(LocalDateTime.now().plusDays(10))
                    .build();

            when(jobOfferRepository.findByIdAndCompanyId(91L, companyId)).thenReturn(Optional.of(approvedOffer));
            when(jobApplicationRepository.findById(applicationId)).thenReturn(Optional.of(testApplication));

            OfferDeliveryEligibilityResponse response = jobOfferService.getDeliveryEligibility(companyId, 91L, recruiterUser.getEmail());

            assertThat(response.getIsEligibleForDelivery()).isTrue();
            assertThat(response.getIneligibilityReasons()).isEmpty();
            assertThat(response.getOfferId()).isEqualTo(91L);
        }
    }

    @Nested
    @DisplayName("7. Tenant Isolation & Security Boundary Tests")
    class TenantIsolationTests {

        @Test
        @DisplayName("Should strictly block user from another company from accessing offer")
        void testTenantIsolation_CrossCompanyAccessBlocked() {
            when(userRepository.findByEmail(otherCompanyUser.getEmail())).thenReturn(Optional.of(otherCompanyUser));

            doThrow(new UnauthorizedException("Access denied: you do not have membership in company " + companyId))
                    .when(companyAccessPolicyService).enforceRecruitmentAccess(eq(companyId), eq(otherCompanyUser.getEmail()), any());

            assertThatThrownBy(() -> jobOfferService.getOfferById(companyId, 50L, otherCompanyUser.getEmail()))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("membership in company");
        }
    }
}
