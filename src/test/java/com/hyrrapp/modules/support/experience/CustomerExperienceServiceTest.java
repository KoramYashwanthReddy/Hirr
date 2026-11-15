package com.hyrrapp.modules.support.experience;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.experience.dto.*;
import com.hyrrapp.modules.support.experience.entity.*;
import com.hyrrapp.modules.support.experience.repository.*;
import com.hyrrapp.modules.support.experience.service.impl.*;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive Unit and Invariant Test Suite for HirrApp Module 89
 * Customer Satisfaction, Customer Effort & Repeat-Contact Analytics
 */
@ExtendWith(MockitoExtension.class)
public class CustomerExperienceServiceTest {

    @Mock private SurveyRepository surveyRepository;
    @Mock private SurveyVersionRepository surveyVersionRepository;
    @Mock private SurveyQuestionRepository surveyQuestionRepository;
    @Mock private FeedbackInvitationRepository invitationRepository;
    @Mock private FeedbackResponseRepository responseRepository;
    @Mock private FeedbackQuestionResponseRepository questionResponseRepository;
    @Mock private RepeatContactRepository repeatContactRepository;
    @Mock private RepeatContactCorrectionRepository repeatContactCorrectionRepository;
    @Mock private CustomerExperienceAuditEventRepository auditEventRepository;
    @Mock private SupportTicketService ticketService;
    @Mock private NotificationService notificationService;
    @Mock private SupportAuthorizationService authorizationService;

    private ObjectMapper objectMapper;
    private SurveyManagementServiceImpl surveyService;
    private FeedbackInvitationServiceImpl invitationService;
    private FeedbackCollectionServiceImpl feedbackService;
    private RepeatContactServiceImpl repeatContactService;
    private CustomerExperienceAnalyticsServiceImpl analyticsService;
    private SupportSecurityEvaluator securityEvaluator;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        surveyService = new SurveyManagementServiceImpl(
                surveyRepository,
                surveyVersionRepository,
                surveyQuestionRepository,
                auditEventRepository,
                objectMapper
        );

        invitationService = new FeedbackInvitationServiceImpl(
                invitationRepository,
                surveyRepository,
                ticketService,
                auditEventRepository,
                notificationService
        );

        feedbackService = new FeedbackCollectionServiceImpl(
                responseRepository,
                questionResponseRepository,
                invitationRepository,
                surveyRepository,
                surveyQuestionRepository,
                ticketService,
                auditEventRepository
        );

        repeatContactService = new RepeatContactServiceImpl(
                repeatContactRepository,
                repeatContactCorrectionRepository,
                ticketService,
                auditEventRepository
        );

        analyticsService = new CustomerExperienceAnalyticsServiceImpl(
                responseRepository,
                invitationRepository,
                repeatContactRepository,
                ticketService
        );

        securityEvaluator = new SupportSecurityEvaluator(authorizationService);

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_MANAGER")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.internal")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();
    }

    @Test
    @DisplayName("Invariant 1: Survey publishing freezes version and captures immutable form snapshot")
    void testSurveyPublishAndImmutability() {
        SurveyEntity survey = SurveyEntity.builder()
                .id(100L)
                .surveyId("srv-100")
                .code("CXS-POST-RES")
                .name("Post Resolution Survey")
                .status("DRAFT")
                .currentVersion(1)
                .build();

        SurveyQuestionEntity question = SurveyQuestionEntity.builder()
                .id(1L)
                .questionId("q-1")
                .survey(survey)
                .questionText("How satisfied are you?")
                .questionType("CSAT_RATING")
                .scaleMin(1)
                .scaleMax(5)
                .requiredFlag(true)
                .displayOrder(1)
                .build();

        when(surveyRepository.findBySurveyId("srv-100")).thenReturn(Optional.of(survey));
        when(surveyQuestionRepository.findBySurvey_SurveyIdOrderByDisplayOrderAsc("srv-100")).thenReturn(List.of(question));
        when(surveyVersionRepository.save(any(SurveyVersionEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(surveyRepository.save(any(SurveyEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        SurveyDto published = surveyService.publishSurvey("srv-100", adminPrincipal);

        assertNotNull(published);
        assertEquals("PUBLISHED", published.getStatus());
        verify(surveyVersionRepository, times(1)).save(any(SurveyVersionEntity.class));
        verify(auditEventRepository, times(1)).save(any(CustomerExperienceAuditEventEntity.class));
        verify(auditEventRepository, times(1)).save(any(CustomerExperienceAuditEventEntity.class));
    }

    @Test
    @DisplayName("Invariant 2: Feedback invitations require terminal ticket status (RESOLVED or CLOSED)")
    void testInvitationEligibility_TerminalTicketRequired() {
        TicketDto inProgressTicket = new TicketDto();
        inProgressTicket.setId(501L);
        inProgressTicket.setPublicReference("TCK-501");
        inProgressTicket.setStatus("IN_PROGRESS");

        when(ticketService.findTicketByReference("TCK-501")).thenReturn(Optional.of(inProgressTicket));

        CreateInvitationRequest request = CreateInvitationRequest.builder()
                .surveyId("CXS-POST-RES")
                .ticketReference("TCK-501")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                invitationService.createInvitation(request, adminPrincipal));

        assertTrue(ex.getMessage().contains("eligible terminal state"));
    }

    @Test
    @DisplayName("Invariant 3: Enforce feedback invitation frequency capping")
    void testInvitationFrequencyCap() {
        TicketDto resolvedTicket = new TicketDto();
        resolvedTicket.setId(502L);
        resolvedTicket.setRequesterUserId(502L);
        resolvedTicket.setPublicReference("TCK-502");
        resolvedTicket.setStatus("RESOLVED");

        SurveyEntity survey = SurveyEntity.builder().surveyId("CXS-POST-RES").currentVersion(1).build();

        when(ticketService.findTicketByReference("TCK-502")).thenReturn(Optional.of(resolvedTicket));
        when(surveyRepository.findBySurveyId("CXS-POST-RES")).thenReturn(Optional.of(survey));
        when(invitationRepository.existsByTicketReferenceAndSurveyIdAndSurveyVersion(eq("TCK-502"), eq("CXS-POST-RES"), eq(1))).thenReturn(false);
        when(invitationRepository.countInvitationsForCustomerSince(eq(502L), any(LocalDateTime.class))).thenReturn(2L);

        CreateInvitationRequest request = CreateInvitationRequest.builder()
                .surveyId("CXS-POST-RES")
                .ticketReference("TCK-502")
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                invitationService.createInvitation(request, adminPrincipal));

        assertTrue(ex.getMessage().contains("Frequency cap exceeded"));
    }

    @Test
    @DisplayName("Invariant 4: Feedback responses reject submission if required questions are missing")
    void testFeedbackResponse_RequiredQuestionValidation() {
        TicketDto resolvedTicket = new TicketDto();
        resolvedTicket.setId(700L);
        resolvedTicket.setPublicReference("TCK-700");
        resolvedTicket.setStatus("RESOLVED");

        SurveyEntity survey = SurveyEntity.builder()
                .surveyId("CXS-STANDARD-POST-RESOLUTION")
                .code("CXS-STANDARD-POST-RESOLUTION")
                .name("Standard Survey")
                .build();

        SurveyQuestionEntity requiredQ = SurveyQuestionEntity.builder()
                .questionId("q-req")
                .questionText("Please rate overall satisfaction")
                .requiredFlag(true)
                .build();

        when(ticketService.findTicketByReference("TCK-700")).thenReturn(Optional.of(resolvedTicket));
        when(responseRepository.existsByTicketReference("TCK-700")).thenReturn(false);
        when(invitationRepository.findByTicketReference("TCK-700")).thenReturn(Collections.emptyList());
        when(surveyRepository.findBySurveyId("CXS-STANDARD-POST-RESOLUTION")).thenReturn(Optional.of(survey));
        when(surveyQuestionRepository.findBySurvey_SurveyIdOrderByDisplayOrderAsc("CXS-STANDARD-POST-RESOLUTION")).thenReturn(List.of(requiredQ));

        SubmitFeedbackResponseRequest request = SubmitFeedbackResponseRequest.builder()
                .answers(Collections.emptyList()) // Missing required question
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                feedbackService.submitFeedback("TCK-700", request, adminPrincipal));

        assertTrue(ex.getMessage().contains("Required survey question unanswered"));
    }

    @Test
    @DisplayName("Invariant 5: Feedback responses prevent silent overwrite for the same ticket")
    void testFeedbackResponse_NoSilentOverwrite() {
        TicketDto resolvedTicket = new TicketDto();
        resolvedTicket.setId(800L);
        resolvedTicket.setPublicReference("TCK-800");

        when(ticketService.findTicketByReference("TCK-800")).thenReturn(Optional.of(resolvedTicket));
        when(responseRepository.existsByTicketReference("TCK-800")).thenReturn(true);

        SubmitFeedbackResponseRequest request = SubmitFeedbackResponseRequest.builder()
                .answers(Collections.emptyList())
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                feedbackService.submitFeedback("TCK-800", request, adminPrincipal));

        assertTrue(ex.getMessage().contains("Feedback response has already been submitted"));
    }

    @Test
    @DisplayName("Invariant 6: Direction-aware CSAT and CES normalization calculations")
    void testCsatAndCesNormalization_DirectionAwareness() {
        // CSAT 5-point scale: rating 4 out of 5 -> (4-1)/(5-1) * 100 = 75.0%
        // CES 7-point scale with HIGHER_IS_MORE_EFFORT: rating 2 out of 7 -> (7-2)/(7-1) * 100 = 83.33% (inverted)
        TicketDto ticket = new TicketDto();
        ticket.setId(900L);
        ticket.setPublicReference("TCK-900");
        ticket.setRequesterUserId(123L);
        ticket.setRequesterEmail("user@example.com");

        SurveyEntity survey = SurveyEntity.builder()
                .surveyId("CXS-STANDARD-POST-RESOLUTION")
                .code("CXS-STANDARD-POST-RESOLUTION")
                .name("Post Resolution Survey")
                .cesDirection("HIGHER_IS_MORE_EFFORT")
                .build();

        SurveyQuestionEntity csatQ = SurveyQuestionEntity.builder()
                .questionId("q-csat")
                .questionText("CSAT question")
                .questionType("CSAT_RATING")
                .scaleMin(1)
                .scaleMax(5)
                .scaleDirection("HIGHER_IS_BETTER")
                .requiredFlag(false)
                .build();

        SurveyQuestionEntity cesQ = SurveyQuestionEntity.builder()
                .questionId("q-ces")
                .questionText("CES question")
                .questionType("CUSTOMER_EFFORT_RATING")
                .scaleMin(1)
                .scaleMax(7)
                .scaleDirection("HIGHER_IS_MORE_EFFORT")
                .requiredFlag(false)
                .build();

        when(ticketService.findTicketByReference("TCK-900")).thenReturn(Optional.of(ticket));
        when(responseRepository.existsByTicketReference("TCK-900")).thenReturn(false);
        when(invitationRepository.findByTicketReference("TCK-900")).thenReturn(Collections.emptyList());
        when(surveyRepository.findBySurveyId("CXS-STANDARD-POST-RESOLUTION")).thenReturn(Optional.of(survey));
        when(surveyQuestionRepository.findBySurvey_SurveyIdOrderByDisplayOrderAsc("CXS-STANDARD-POST-RESOLUTION")).thenReturn(List.of(csatQ, cesQ));
        when(responseRepository.save(any(FeedbackResponseEntity.class))).thenAnswer(inv -> {
            FeedbackResponseEntity e = inv.getArgument(0);
            e.setId(1L);
            return e;
        });

        SubmitFeedbackResponseRequest request = SubmitFeedbackResponseRequest.builder()
                .answers(List.of(
                        SubmitFeedbackResponseRequest.QuestionAnswerInput.builder()
                                .questionId("q-csat")
                                .answerValue("4")
                                .numericRating(4.0)
                                .build(),
                        SubmitFeedbackResponseRequest.QuestionAnswerInput.builder()
                                .questionId("q-ces")
                                .answerValue("2")
                                .numericRating(2.0)
                                .build()
                ))
                .build();

        FeedbackResponseDto dto = feedbackService.submitFeedback("TCK-900", request, adminPrincipal);

        assertNotNull(dto);
        assertEquals(75.0, dto.getNormalizedCsatScore(), 0.01);
        // (7 - 2) / (7 - 1) * 100 = 5/6 * 100 = 83.33%
        assertEquals(83.33, dto.getNormalizedCesScore(), 0.01);
    }

    @Test
    @DisplayName("Invariant 7: Repeat contact detection records provenance and default non-failure")
    void testRepeatContactDetection_Provenance() {
        TicketDto current = new TicketDto();
        current.setId(102L);
        current.setPublicReference("TCK-102");
        current.setRequesterUserId(44L);
        current.setRequesterEmail("client@acme.com");
        current.setCategoryCode("BILLING");
        current.setSubcategoryCode("INVOICING");

        TicketDto prior = new TicketDto();
        prior.setId(101L);
        prior.setPublicReference("TCK-101");
        prior.setRequesterUserId(44L);
        prior.setRequesterEmail("client@acme.com");
        prior.setCategoryCode("BILLING");
        prior.setSubcategoryCode("INVOICING");
        prior.setCreatedAt(Instant.now().minus(3, ChronoUnit.DAYS));

        when(ticketService.findTicketByReference("TCK-102")).thenReturn(Optional.of(current));
        when(repeatContactRepository.existsBySubsequentTicketReference("TCK-102")).thenReturn(false);
        when(ticketService.getAllTickets()).thenReturn(List.of(current, prior));
        when(repeatContactRepository.save(any(RepeatContactEntity.class))).thenAnswer(inv -> {
            RepeatContactEntity e = inv.getArgument(0);
            e.setId(1L);
            return e;
        });

        RepeatContactDto rc = repeatContactService.detectRepeatContact("TCK-102");

        assertNotNull(rc);
        assertEquals("TCK-102", rc.getSubsequentTicketReference());
        assertEquals("TCK-101", rc.getOriginalTicketReference());
        assertEquals("HIGH", rc.getMatchingConfidence());
        assertEquals("SAME_SUBCATEGORY_WINDOW", rc.getMatchingMethod());
        assertFalse(Boolean.TRUE.equals(rc.getIsResolutionFailure()), "A repeat contact must NOT be a resolution failure by default");
    }

    @Test
    @DisplayName("Invariant 8: Repeat contact manual correction is recorded with audit history")
    void testRepeatContactCorrection_Audited() {
        RepeatContactEntity entity = RepeatContactEntity.builder()
                .id(500L)
                .repeatId("CXRC-12345678")
                .subsequentTicketReference("TCK-202")
                .originalTicketReference("TCK-201")
                .matchingConfidence("MEDIUM")
                .status("DETECTED")
                .isResolutionFailure(false)
                .build();

        when(repeatContactRepository.findByRepeatId("CXRC-12345678")).thenReturn(Optional.of(entity));
        when(repeatContactRepository.save(any(RepeatContactEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CorrectRepeatContactRequest request = CorrectRepeatContactRequest.builder()
                .newStatus("CONFIRMED")
                .newConfidence("CONFIRMED_REPEAT")
                .isResolutionFailure(true)
                .correctionReason("Customer confirmed previous fix did not work.")
                .build();

        RepeatContactDto updated = repeatContactService.correctClassification("CXRC-12345678", request, adminPrincipal);

        assertNotNull(updated);
        assertTrue(Boolean.TRUE.equals(updated.getIsResolutionFailure()));
        assertEquals("CONFIRMED_REPEAT", updated.getMatchingConfidence());

        verify(repeatContactCorrectionRepository, times(1)).save(any(RepeatContactCorrectionEntity.class));
        verify(auditEventRepository, times(1)).save(any(CustomerExperienceAuditEventEntity.class));
    }

    @Test
    @DisplayName("Invariant 9: Zero-denominator safety in Response Rate returns null instead of dividing by zero")
    void testResponseRate_ZeroDenominatorSafety() {
        when(invitationRepository.countEligibleSentInvitations(any(), any(), any())).thenReturn(0L);

        Double responseRate = analyticsService.calculateResponseRate(
                null,
                LocalDateTime.now().minusDays(30),
                LocalDateTime.now()
        );

        assertNull(responseRate, "Response rate must be null when denominator (total sent) is 0");
    }

    @Test
    @DisplayName("Invariant 10: Repeat Contact Rate calculation percentage formula")
    void testRepeatContactRate_Calculation() {
        RepeatContactEntity rc = RepeatContactEntity.builder()
                .id(1L)
                .status("CONFIRMED")
                .elapsedHours(24.0)
                .matchingMethod("SAME_CUSTOMER_WINDOW")
                .matchingConfidence("HIGH")
                .isResolutionFailure(false)
                .build();

        TicketDto t1 = new TicketDto();
        t1.setId(1L);
        TicketDto t2 = new TicketDto();
        t2.setId(2L);

        when(repeatContactRepository.findRepeatContactsForPeriod(any(), any(), any())).thenReturn(List.of(rc));
        when(ticketService.getAllTickets()).thenReturn(List.of(t1, t2));

        RepeatContactAnalyticsDto analytics = analyticsService.getRepeatContactAnalytics(
                null,
                LocalDateTime.now().minusDays(30),
                LocalDateTime.now()
        );

        assertNotNull(analytics);
        assertEquals(50.0, analytics.getRepeatContactRate(), 0.01, "1 repeat out of 2 tickets = 50.0%");
    }

    @Test
    @DisplayName("Invariant 11: Auditor Zero-Mutation Guard blocks all modifying CX actions for ROLE_SUPPORT_AUDITOR")
    void testAuditorZeroMutationGuard() {
        // Auditor can view
        assertTrue(securityEvaluator.canViewCustomerExperience(auditorPrincipal));

        // Auditor CANNOT manage surveys
        assertFalse(securityEvaluator.canManageFeedbackSurveys(auditorPrincipal));

        // Auditor CANNOT manage invitations
        assertFalse(securityEvaluator.canManageFeedbackInvitations(auditorPrincipal));

        // Auditor CANNOT submit feedback
        assertFalse(securityEvaluator.canSubmitFeedbackResponse(auditorPrincipal));

        // Auditor CANNOT correct repeat contacts
        assertFalse(securityEvaluator.canCorrectRepeatContactClassification(auditorPrincipal));
    }
}
