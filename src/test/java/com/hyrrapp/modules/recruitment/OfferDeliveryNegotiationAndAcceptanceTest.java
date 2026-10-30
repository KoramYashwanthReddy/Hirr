package com.hyrrapp.modules.recruitment;

import com.hyrrapp.common.api.PageResponse;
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
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.scheduler.OfferExpirationScheduler;
import com.hyrrapp.modules.recruitment.service.CompensationRulesEngine;
import com.hyrrapp.modules.recruitment.service.JobOfferService;
import com.hyrrapp.modules.recruitment.service.impl.OfferDeliveryAndNegotiationServiceImpl;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 26: Offer Delivery, Negotiation, Acceptance & Expiration Management Tests")
class OfferDeliveryNegotiationAndAcceptanceTest {

    @Mock private JobOfferRepository jobOfferRepository;
    @Mock private JobOfferActionRepository jobOfferActionRepository;
    @Mock private OfferDeliveryAttemptRepository offerDeliveryAttemptRepository;
    @Mock private OfferNegotiationRepository offerNegotiationRepository;
    @Mock private JobApplicationRepository jobApplicationRepository;
    @Mock private JobPostingRepository jobPostingRepository;
    @Mock private CompanyRepository companyRepository;
    @Mock private UserRepository userRepository;
    @Mock private CompanyAccessPolicyService companyAccessPolicyService;
    @Mock private JobOfferService jobOfferService;
    @Mock private CompensationRulesEngine compensationRulesEngine;

    @Mock private ObjectProvider<ApplicationLifecycleEngine> applicationLifecycleEngineProvider;
    @Mock private ApplicationLifecycleEngine applicationLifecycleEngine;

    @Mock private ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider;
    @Mock private EmailCommunicationService emailCommunicationService;

    @Mock private ObjectProvider<NotificationService> notificationServiceProvider;
    @Mock private NotificationService notificationService;

    private OfferDeliveryAndNegotiationServiceImpl service;
    private OfferExpirationScheduler scheduler;

    private User recruiter;
    private User candidate;
    private User otherCandidate;
    private JobOffer approvedOffer;
    private JobOffer extendedOffer;
    private JobApplication application;
    private JobPosting jobPosting;
    private Company company;

    private final Long COMPANY_ID = 100L;
    private final Long OFFER_ID = 200L;
    private final Long CANDIDATE_ID = 300L;
    private final Long OTHER_CANDIDATE_ID = 301L;
    private final Long APPLICATION_ID = 400L;
    private final Long JOB_ID = 500L;

    @BeforeEach
    void setUp() {
        lenient().when(applicationLifecycleEngineProvider.getIfAvailable()).thenReturn(applicationLifecycleEngine);
        lenient().when(emailCommunicationServiceProvider.getIfAvailable()).thenReturn(emailCommunicationService);
        lenient().when(notificationServiceProvider.getIfAvailable()).thenReturn(notificationService);

        service = new OfferDeliveryAndNegotiationServiceImpl(
                jobOfferRepository,
                jobOfferActionRepository,
                offerDeliveryAttemptRepository,
                offerNegotiationRepository,
                jobApplicationRepository,
                jobPostingRepository,
                companyRepository,
                userRepository,
                companyAccessPolicyService,
                jobOfferService,
                compensationRulesEngine,
                applicationLifecycleEngineProvider,
                emailCommunicationServiceProvider,
                notificationServiceProvider
        );

        scheduler = new OfferExpirationScheduler(service);

        recruiter = User.builder()
                .id(999L)
                .email("recruiter@example.com")
                .firstName("Rachel")
                .lastName("Recruiter")
                .name("Rachel Recruiter")
                .role(Role.RECRUITER)
                .build();

        candidate = User.builder()
                .id(CANDIDATE_ID)
                .email("candidate@example.com")
                .firstName("Charlie")
                .lastName("Candidate")
                .name("Charlie Candidate")
                .role(Role.USER)
                .build();

        otherCandidate = User.builder()
                .id(OTHER_CANDIDATE_ID)
                .email("other@example.com")
                .firstName("Oscar")
                .lastName("Other")
                .name("Oscar Other")
                .role(Role.USER)
                .build();

        company = Company.builder()
                .id(COMPANY_ID)
                .name("Acme Corp")
                .build();

        jobPosting = JobPosting.builder()
                .id(JOB_ID)
                .title("Senior Backend Engineer")
                .companyId(COMPANY_ID)
                .build();

        application = JobApplication.builder()
                .id(APPLICATION_ID)
                .companyId(COMPANY_ID)
                .jobId(JOB_ID)
                .userId(CANDIDATE_ID)
                .status(ApplicationStatus.OFFER)
                .build();

        approvedOffer = JobOffer.builder()
                .id(OFFER_ID)
                .companyId(COMPANY_ID)
                .applicationId(APPLICATION_ID)
                .jobId(JOB_ID)
                .candidateId(CANDIDATE_ID)
                .status(OfferStatus.APPROVED)
                .baseSalary(new BigDecimal("150000.00"))
                .currency("USD")
                .payPeriod("ANNUAL")
                .variableCompensation(new BigDecimal("20000.00"))
                .signOnBonus(new BigDecimal("10000.00"))
                .offerLetterDocumentId(900L)
                .expirationDate(LocalDateTime.now().plusDays(7))
                .isSuperseded(false)
                .requiresApproval(true)
                .createdByUserId(recruiter.getId())
                .version(1L)
                .build();

        extendedOffer = JobOffer.builder()
                .id(OFFER_ID)
                .companyId(COMPANY_ID)
                .applicationId(APPLICATION_ID)
                .jobId(JOB_ID)
                .candidateId(CANDIDATE_ID)
                .status(OfferStatus.EXTENDED)
                .baseSalary(new BigDecimal("150000.00"))
                .currency("USD")
                .payPeriod("ANNUAL")
                .variableCompensation(new BigDecimal("20000.00"))
                .signOnBonus(new BigDecimal("10000.00"))
                .offerLetterDocumentId(900L)
                .extendedAt(LocalDateTime.now().minusHours(2))
                .expirationDate(LocalDateTime.now().plusDays(5))
                .isSuperseded(false)
                .createdByUserId(recruiter.getId())
                .version(2L)
                .build();

        lenient().when(userRepository.findByEmail("recruiter@example.com")).thenReturn(Optional.of(recruiter));
        lenient().when(userRepository.findByEmail("candidate@example.com")).thenReturn(Optional.of(candidate));
        lenient().when(userRepository.findByEmail("other@example.com")).thenReturn(Optional.of(otherCandidate));
        lenient().when(userRepository.findById(CANDIDATE_ID)).thenReturn(Optional.of(candidate));
        lenient().when(jobApplicationRepository.findById(APPLICATION_ID)).thenReturn(Optional.of(application));
        lenient().when(jobPostingRepository.findById(JOB_ID)).thenReturn(Optional.of(jobPosting));
        lenient().when(companyRepository.findById(COMPANY_ID)).thenReturn(Optional.of(company));
    }

    // ─── 1. OFFER DELIVERY & IDEMPOTENCY TESTS ───

    @Nested
    @DisplayName("Offer Delivery & Gating Tests")
    class OfferDeliveryTests {

        @Test
        @DisplayName("Gating Check: Rejects delivery if offer is not eligible")
        void initiateDelivery_ineligibleOffer_throwsException() {
            when(jobOfferService.getDeliveryEligibility(COMPANY_ID, OFFER_ID, "recruiter@example.com"))
                    .thenReturn(OfferDeliveryEligibilityResponse.builder()
                            .isEligibleForDelivery(false)
                            .ineligibilityReasons(List.of("Offer status is DRAFT; must be APPROVED", "Document not generated"))
                            .build());

            OfferDeliveryRequest request = OfferDeliveryRequest.builder()
                    .idempotencyKey("key-ineligible-1")
                    .build();

            assertThatThrownBy(() -> service.initiateDelivery(COMPANY_ID, OFFER_ID, request, "recruiter@example.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot deliver offer: Offer status is DRAFT; must be APPROVED; Document not generated");

            verify(jobOfferRepository, never()).save(any());
        }

        @Test
        @DisplayName("Successful Delivery: Transitions offer to EXTENDED, records attempt & sends communication")
        void initiateDelivery_success_transitionsToExtended() {
            when(jobOfferService.getDeliveryEligibility(COMPANY_ID, OFFER_ID, "recruiter@example.com"))
                    .thenReturn(OfferDeliveryEligibilityResponse.builder()
                            .isEligibleForDelivery(true)
                            .ineligibilityReasons(Collections.emptyList())
                            .build());

            when(offerDeliveryAttemptRepository.findByIdempotencyKey("key-valid-1")).thenReturn(Optional.empty());
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(approvedOffer));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            when(offerDeliveryAttemptRepository.save(any(OfferDeliveryAttempt.class))).thenAnswer(inv -> {
                OfferDeliveryAttempt att = inv.getArgument(0);
                att.setId(777L);
                return att;
            });

            OfferDeliveryRequest request = OfferDeliveryRequest.builder()
                    .idempotencyKey("key-valid-1")
                    .deliveryChannel("EMAIL")
                    .customMessage("Excited to make this offer!")
                    .build();

            OfferDeliveryAttemptDto result = service.initiateDelivery(COMPANY_ID, OFFER_ID, request, "recruiter@example.com");

            assertThat(result).isNotNull();
            assertThat(result.getId()).isEqualTo(777L);
            assertThat(result.getStatus()).isEqualTo(DeliveryAttemptStatus.DELIVERED);
            assertThat(result.getIsResend()).isFalse();

            // Verify offer status changed to EXTENDED
            assertThat(approvedOffer.getStatus()).isEqualTo(OfferStatus.EXTENDED);
            assertThat(approvedOffer.getExtendedAt()).isNotNull();

            // Verify audit action logged
            verify(jobOfferActionRepository).save(argThat(action ->
                    action.getActionType() == JobOfferActionType.DELIVERED &&
                    action.getNewStatus().equals("EXTENDED")));

            // Verify email dispatched with correct idempotencyKey
            verify(emailCommunicationService).sendEmail(argThat(req ->
                    req.getIdempotencyKey().equals("key-valid-1") &&
                    req.getRecipientEmail().equals("candidate@example.com")));

            // Verify notification sent
            verify(notificationService).createNotification(argThat(cmd ->
                    cmd.getUserId().equals(CANDIDATE_ID) &&
                    cmd.getTitle().contains("Employment Offer")));
        }

        @Test
        @DisplayName("Idempotency: Re-submitting with identical key returns recorded attempt without re-dispatching")
        void initiateDelivery_idempotentDuplicate_returnsExistingAttempt() {
            OfferDeliveryAttempt existing = OfferDeliveryAttempt.builder()
                    .id(555L)
                    .offerId(OFFER_ID)
                    .companyId(COMPANY_ID)
                    .candidateId(CANDIDATE_ID)
                    .deliveryChannel("EMAIL")
                    .recipientEmail("candidate@example.com")
                    .idempotencyKey("key-dup-1")
                    .status(DeliveryAttemptStatus.DELIVERED)
                    .providerMessageId("MSG-PREV-123")
                    .isResend(false)
                    .attemptTimestamp(LocalDateTime.now().minusMinutes(5))
                    .build();

            when(offerDeliveryAttemptRepository.findByIdempotencyKey("key-dup-1")).thenReturn(Optional.of(existing));

            OfferDeliveryRequest request = OfferDeliveryRequest.builder()
                    .idempotencyKey("key-dup-1")
                    .build();

            OfferDeliveryAttemptDto result = service.initiateDelivery(COMPANY_ID, OFFER_ID, request, "recruiter@example.com");

            assertThat(result.getId()).isEqualTo(555L);
            assertThat(result.getProviderMessageId()).isEqualTo("MSG-PREV-123");

            // Verify no second email sent
            verify(emailCommunicationService, never()).sendEmail(any());
            verify(jobOfferRepository, never()).save(any());
        }

        @Test
        @DisplayName("Resend: Dispatches reminder with isResend = true on EXTENDED offer")
        void resendOffer_extendedOffer_succeeds() {
            when(offerDeliveryAttemptRepository.findByIdempotencyKey("key-resend-1")).thenReturn(Optional.empty());
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));
            when(offerDeliveryAttemptRepository.save(any(OfferDeliveryAttempt.class))).thenAnswer(inv -> {
                OfferDeliveryAttempt att = inv.getArgument(0);
                att.setId(888L);
                return att;
            });

            OfferDeliveryRequest request = OfferDeliveryRequest.builder()
                    .idempotencyKey("key-resend-1")
                    .deliveryChannel("EMAIL")
                    .build();

            OfferDeliveryAttemptDto result = service.resendOffer(COMPANY_ID, OFFER_ID, request, "recruiter@example.com");

            assertThat(result.getIsResend()).isTrue();
            assertThat(result.getStatus()).isEqualTo(DeliveryAttemptStatus.DELIVERED);

            verify(jobOfferActionRepository).save(argThat(a -> a.getActionType() == JobOfferActionType.RESENT));
            verify(emailCommunicationService).sendEmail(argThat(req ->
                    Boolean.TRUE.equals(req.getTemplateVariables().get("isResend"))));
        }

        @Test
        @DisplayName("Resend: Fails if offer is expired")
        void resendOffer_expiredOffer_throwsException() {
            extendedOffer.setExpirationDate(LocalDateTime.now().minusDays(1));
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));

            OfferDeliveryRequest request = OfferDeliveryRequest.builder()
                    .idempotencyKey("key-resend-exp")
                    .build();

            assertThatThrownBy(() -> service.resendOffer(COMPANY_ID, OFFER_ID, request, "recruiter@example.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot resend expired offer");
        }
    }

    // ─── 2. CANDIDATE WORKSPACE & VIEW RECORDING TESTS ───

    @Nested
    @DisplayName("Candidate Workspace & View Tracking Tests")
    class CandidateWorkspaceTests {

        @Test
        @DisplayName("Candidate View: First view records viewed timestamp, increments count, logs audit action")
        void getCandidateOffer_firstView_recordsTimestampAndAudit() {
            extendedOffer.setCandidateViewedAt(null);
            extendedOffer.setCandidateViewCount(0);

            when(jobOfferRepository.findById(OFFER_ID)).thenReturn(Optional.of(extendedOffer));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            CandidateOfferDetailDto result = service.getCandidateOffer(OFFER_ID, "candidate@example.com");

            assertThat(result).isNotNull();
            assertThat(extendedOffer.getCandidateViewedAt()).isNotNull();
            assertThat(extendedOffer.getCandidateViewCount()).isEqualTo(1);

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.VIEWED_BY_CANDIDATE));
        }

        @Test
        @DisplayName("Candidate Isolation: Candidate cannot view another candidate's offer")
        void getCandidateOffer_wrongCandidate_throwsUnauthorized() {
            when(jobOfferRepository.findById(OFFER_ID)).thenReturn(Optional.of(extendedOffer));

            assertThatThrownBy(() -> service.getCandidateOffer(OFFER_ID, "other@example.com"))
                    .isInstanceOf(UnauthorizedException.class)
                    .hasMessageContaining("offer does not belong to authenticated candidate");
        }

        @Test
        @DisplayName("Candidate Offers List: Returns only offers for authenticated candidate")
        void getCandidateOffers_returnsCandidatesOffers() {
            Page<JobOffer> page = new PageImpl<>(List.of(extendedOffer));
            when(jobOfferRepository.findByCandidateIdAndIsSupersededFalse(eq(CANDIDATE_ID), any(Pageable.class)))
                    .thenReturn(page);

            PageResponse<CandidateOfferDetailDto> response = service.getCandidateOffers("candidate@example.com", PageRequest.of(0, 10));

            assertThat(response.getContent()).hasSize(1);
            assertThat(response.getContent().get(0).getId()).isEqualTo(OFFER_ID);
        }
    }

    // ─── 3. NEGOTIATION & COUNTERPROPOSAL TESTS ───

    @Nested
    @DisplayName("Offer Negotiation Tests")
    class OfferNegotiationTests {

        @Test
        @DisplayName("Submit Counterproposal: Transitions offer to NEGOTIATION_IN_PROGRESS and creates round #1")
        void submitCounterproposal_success_transitionsOfferStatus() {
            when(jobOfferRepository.findById(OFFER_ID)).thenReturn(Optional.of(extendedOffer));
            when(offerNegotiationRepository.countByOfferId(OFFER_ID)).thenReturn(0L);
            when(offerNegotiationRepository.save(any(OfferNegotiation.class))).thenAnswer(inv -> {
                OfferNegotiation n = inv.getArgument(0);
                n.setId(111L);
                return n;
            });
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            CandidateCounterproposalRequest request = CandidateCounterproposalRequest.builder()
                    .proposedBaseSalary(new BigDecimal("165000.00"))
                    .currency("USD")
                    .payPeriod("ANNUAL")
                    .proposedVariableCompensation(new BigDecimal("25000.00"))
                    .comments("Requesting adjustment aligned with market rate.")
                    .build();

            OfferNegotiationProposalDto result = service.submitCounterproposal(OFFER_ID, request, "candidate@example.com");

            assertThat(result.getRoundNumber()).isEqualTo(1);
            assertThat(result.getCounterBaseSalary()).isEqualByComparingTo("165000.00");
            assertThat(result.getStatus()).isEqualTo("PENDING_REVIEW");

            // Verify offer status changed
            assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.NEGOTIATION_IN_PROGRESS);

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.COUNTERPROPOSAL_SUBMITTED));
        }

        @Test
        @DisplayName("Submit Counterproposal: Rejects counter on expired offer")
        void submitCounterproposal_expiredOffer_throwsException() {
            extendedOffer.setExpirationDate(LocalDateTime.now().minusDays(2));
            when(jobOfferRepository.findById(OFFER_ID)).thenReturn(Optional.of(extendedOffer));

            CandidateCounterproposalRequest request = CandidateCounterproposalRequest.builder()
                    .proposedBaseSalary(new BigDecimal("165000.00"))
                    .build();

            assertThatThrownBy(() -> service.submitCounterproposal(OFFER_ID, request, "candidate@example.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot counter-propose on an expired offer");
        }

        @Test
        @DisplayName("Employer Response: ACCEPT without revised offer updates terms directly and restores EXTENDED")
        void respondToCounterproposal_accept_updatesTerms() {
            OfferNegotiation negotiation = OfferNegotiation.builder()
                    .id(111L)
                    .offerId(OFFER_ID)
                    .roundNumber(1)
                    .counterBaseSalary(new BigDecimal("165000.00"))
                    .counterCurrency("USD")
                    .counterPayPeriod("ANNUAL")
                    .counterVariableCompensation(new BigDecimal("25000.00"))
                    .status("PENDING_REVIEW")
                    .submittedByUserId(CANDIDATE_ID)
                    .build();

            extendedOffer.setStatus(OfferStatus.NEGOTIATION_IN_PROGRESS);

            when(offerNegotiationRepository.findById(111L)).thenReturn(Optional.of(negotiation));
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));
            when(offerNegotiationRepository.save(any(OfferNegotiation.class))).thenAnswer(inv -> inv.getArgument(0));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            EmployerNegotiationResponseRequest request = EmployerNegotiationResponseRequest.builder()
                    .action("ACCEPT")
                    .reviewNotes("Agreed to counter terms.")
                    .build();

            OfferNegotiationProposalDto result = service.respondToCounterproposal(COMPANY_ID, 111L, request, "recruiter@example.com");

            assertThat(result.getStatus()).isEqualTo("ACCEPTED");
            assertThat(extendedOffer.getBaseSalary()).isEqualByComparingTo("165000.00");
            assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.EXTENDED);

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.COUNTERPROPOSAL_ACCEPTED));
        }

        @Test
        @DisplayName("Employer Response: REJECT restores offer to EXTENDED without changing terms")
        void respondToCounterproposal_reject_restoresExtended() {
            OfferNegotiation negotiation = OfferNegotiation.builder()
                    .id(112L)
                    .offerId(OFFER_ID)
                    .roundNumber(1)
                    .counterBaseSalary(new BigDecimal("200000.00"))
                    .status("PENDING_REVIEW")
                    .submittedByUserId(CANDIDATE_ID)
                    .build();

            extendedOffer.setStatus(OfferStatus.NEGOTIATION_IN_PROGRESS);

            when(offerNegotiationRepository.findById(112L)).thenReturn(Optional.of(negotiation));
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));
            when(offerNegotiationRepository.save(any(OfferNegotiation.class))).thenAnswer(inv -> inv.getArgument(0));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            EmployerNegotiationResponseRequest request = EmployerNegotiationResponseRequest.builder()
                    .action("REJECT")
                    .reviewNotes("Cannot match requested base salary.")
                    .build();

            OfferNegotiationProposalDto result = service.respondToCounterproposal(COMPANY_ID, 112L, request, "recruiter@example.com");

            assertThat(result.getStatus()).isEqualTo("REJECTED");
            assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.EXTENDED);
            assertThat(extendedOffer.getBaseSalary()).isEqualByComparingTo("150000.00"); // Unchanged

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.COUNTERPROPOSAL_REJECTED));
        }
    }

    // ─── 4. ACCEPTANCE, REJECTION & MODULE 14 LIFECYCLE TESTS ───

    @Nested
    @DisplayName("Offer Acceptance & Rejection Lifecycle Tests")
    class OfferAcceptanceLifecycleTests {

        @Test
        @DisplayName("Atomic Acceptance: Transitions offer to ACCEPTED and triggers Module 14 to HIRED")
        void acceptOffer_success_transitionsToHired() {
            when(jobOfferRepository.findById(OFFER_ID)).thenReturn(Optional.of(extendedOffer));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            CandidateOfferResponseRequest request = CandidateOfferResponseRequest.builder()
                    .accepted(true)
                    .termsAcknowledged(true)
                    .build();

            CandidateOfferDetailDto result = service.acceptOffer(OFFER_ID, request, "candidate@example.com");

            assertThat(result).isNotNull();
            assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.ACCEPTED);
            assertThat(extendedOffer.getAcceptedAt()).isNotNull();
            assertThat(extendedOffer.getDecisionDate()).isNotNull();

            // Verify audit action
            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.ACCEPTED));

            // CRITICAL: Verify Module 14 ApplicationLifecycleEngine was invoked to transition application to HIRED
            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(captor.capture());

            ApplicationTransitionCommand cmd = captor.getValue();
            assertThat(cmd.getApplicationId()).isEqualTo(APPLICATION_ID);
            assertThat(cmd.getTargetStatus()).isEqualTo(ApplicationStatus.HIRED);
            assertThat(cmd.isCandidateInitiated()).isTrue();
            assertThat(cmd.getActorEmail()).isEqualTo("candidate@example.com");
        }

        @Test
        @DisplayName("Acceptance Race Condition: Rejects acceptance if offer has expired")
        void acceptOffer_expired_throwsException() {
            extendedOffer.setExpirationDate(LocalDateTime.now().minusMinutes(5));
            when(jobOfferRepository.findById(OFFER_ID)).thenReturn(Optional.of(extendedOffer));

            CandidateOfferResponseRequest request = CandidateOfferResponseRequest.builder()
                    .accepted(true)
                    .build();

            assertThatThrownBy(() -> service.acceptOffer(OFFER_ID, request, "candidate@example.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot accept expired offer");

            verify(applicationLifecycleEngine, never()).executeTransition(any());
        }

        @Test
        @DisplayName("Offer Decline: Transitions offer to DECLINED and triggers Module 14 to REJECTED")
        void declineOffer_success_transitionsToRejected() {
            when(jobOfferRepository.findById(OFFER_ID)).thenReturn(Optional.of(extendedOffer));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            CandidateOfferResponseRequest request = CandidateOfferResponseRequest.builder()
                    .accepted(false)
                    .declineReason("Accepted another role with remote work flexibility.")
                    .build();

            CandidateOfferDetailDto result = service.declineOffer(OFFER_ID, request, "candidate@example.com");

            assertThat(result).isNotNull();
            assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.DECLINED);
            assertThat(extendedOffer.getDeclineReason()).contains("Accepted another role");

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.DECLINED));

            ArgumentCaptor<ApplicationTransitionCommand> captor = ArgumentCaptor.forClass(ApplicationTransitionCommand.class);
            verify(applicationLifecycleEngine).executeTransition(captor.capture());

            ApplicationTransitionCommand cmd = captor.getValue();
            assertThat(cmd.getApplicationId()).isEqualTo(APPLICATION_ID);
            assertThat(cmd.getTargetStatus()).isEqualTo(ApplicationStatus.REJECTED);
            assertThat(cmd.isCandidateInitiated()).isTrue();
        }
    }

    // ─── 5. WITHDRAWAL & DEADLINE EXTENSION TESTS ───

    @Nested
    @DisplayName("Offer Withdrawal & Deadline Extension Tests")
    class WithdrawalAndExtensionTests {

        @Test
        @DisplayName("Withdrawal: Sets status to WITHDRAWN and notifies candidate")
        void withdrawOffer_success_setsWithdrawn() {
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            OfferWithdrawalRequest request = OfferWithdrawalRequest.builder()
                    .withdrawalReason("Position closed due to organizational restructuring.")
                    .build();

            JobOfferDto result = service.withdrawOffer(COMPANY_ID, OFFER_ID, request, "recruiter@example.com");

            assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.WITHDRAWN);
            assertThat(extendedOffer.getWithdrawnReason()).contains("organizational restructuring");
            assertThat(extendedOffer.getWithdrawnAt()).isNotNull();

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.WITHDRAWN));

            verify(notificationService).createNotification(argThat(cmd ->
                    cmd.getUserId().equals(CANDIDATE_ID) &&
                    cmd.getTitle().contains("Rescinded")));
        }

        @Test
        @DisplayName("Withdrawal Guard: Cannot withdraw already accepted offer")
        void withdrawOffer_alreadyAccepted_throwsException() {
            extendedOffer.setStatus(OfferStatus.ACCEPTED);
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));

            OfferWithdrawalRequest request = OfferWithdrawalRequest.builder()
                    .withdrawalReason("Change of mind")
                    .build();

            assertThatThrownBy(() -> service.withdrawOffer(COMPANY_ID, OFFER_ID, request, "recruiter@example.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot withdraw an offer that has already been ACCEPTED");
        }

        @Test
        @DisplayName("Deadline Extension: Extends deadline and reopens EXPIRED offer to EXTENDED")
        void extendDeadline_expiredOffer_reopensToExtended() {
            extendedOffer.setStatus(OfferStatus.EXPIRED);
            extendedOffer.setExpirationDate(LocalDateTime.now().minusDays(1));

            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));
            when(jobOfferRepository.save(any(JobOffer.class))).thenAnswer(inv -> inv.getArgument(0));

            LocalDateTime newDeadline = LocalDateTime.now().plusDays(10);
            OfferDeadlineExtensionRequest request = OfferDeadlineExtensionRequest.builder()
                    .newExpirationDate(newDeadline)
                    .reason("Candidate requested more time to review benefits.")
                    .build();

            JobOfferDto result = service.extendDeadline(COMPANY_ID, OFFER_ID, request, "recruiter@example.com");

            assertThat(extendedOffer.getStatus()).isEqualTo(OfferStatus.EXTENDED);
            assertThat(extendedOffer.getExpirationDate()).isEqualTo(newDeadline);
            assertThat(extendedOffer.getExtensionReason()).contains("more time");

            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.DEADLINE_EXTENDED));
        }

        @Test
        @DisplayName("Deadline Extension Validation: Rejects past date")
        void extendDeadline_pastDate_throwsException() {
            when(jobOfferRepository.findByIdAndCompanyId(OFFER_ID, COMPANY_ID)).thenReturn(Optional.of(extendedOffer));

            OfferDeadlineExtensionRequest request = OfferDeadlineExtensionRequest.builder()
                    .newExpirationDate(LocalDateTime.now().minusHours(1))
                    .reason("Invalid past date")
                    .build();

            assertThatThrownBy(() -> service.extendDeadline(COMPANY_ID, OFFER_ID, request, "recruiter@example.com"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("New expiration date must be in the future");
        }
    }

    // ─── 6. EXPIRATION ENGINE & SCHEDULER TESTS ───

    @Nested
    @DisplayName("Expiration Engine & Scheduler Tests")
    class ExpirationEngineTests {

        @Test
        @DisplayName("Process Expired Offers: Finds past-deadline offers, transitions to EXPIRED, and logs audit")
        void processExpiredOffers_transitionsToExpired() {
            JobOffer pastDeadlineOffer1 = JobOffer.builder()
                    .id(201L)
                    .status(OfferStatus.EXTENDED)
                    .expirationDate(LocalDateTime.now().minusHours(3))
                    .candidateId(CANDIDATE_ID)
                    .applicationId(APPLICATION_ID)
                    .isSuperseded(false)
                    .build();

            when(jobOfferRepository.findByStatusAndExpirationDateBeforeAndIsSupersededFalse(
                    eq(OfferStatus.EXTENDED), any(LocalDateTime.class)))
                    .thenReturn(List.of(pastDeadlineOffer1));
            when(jobOfferRepository.findByStatusAndExpirationDateBeforeAndIsSupersededFalse(
                    eq(OfferStatus.NEGOTIATION_IN_PROGRESS), any(LocalDateTime.class)))
                    .thenReturn(Collections.emptyList());

            int count = service.processExpiredOffers();

            assertThat(count).isEqualTo(1);
            assertThat(pastDeadlineOffer1.getStatus()).isEqualTo(OfferStatus.EXPIRED);

            verify(jobOfferRepository).save(pastDeadlineOffer1);
            verify(jobOfferActionRepository).save(argThat(a ->
                    a.getActionType() == JobOfferActionType.EXPIRED &&
                    a.getActorRole().equals("SYSTEM")));

            verify(notificationService).createNotification(argThat(cmd ->
                    cmd.getUserId().equals(CANDIDATE_ID) &&
                    cmd.getTitle().contains("Expired")));
        }

        @Test
        @DisplayName("Scheduler: Triggers processExpiredOffers cleanly")
        void scheduler_triggersProcessCleanly() {
            when(jobOfferRepository.findByStatusAndExpirationDateBeforeAndIsSupersededFalse(any(), any()))
                    .thenReturn(Collections.emptyList());

            scheduler.runOfferExpirationCheck();

            verify(jobOfferRepository, atLeastOnce())
                    .findByStatusAndExpirationDateBeforeAndIsSupersededFalse(eq(OfferStatus.EXTENDED), any());
        }
    }
}
