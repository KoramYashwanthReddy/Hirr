package com.hyrrapp.modules.support.customer.feedback;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.modules.support.customer.feedback.dto.*;
import com.hyrrapp.modules.support.customer.feedback.service.impl.CustomerSupportFeedbackServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerSupportFeedbackServiceTest {

    @Mock
    private SupportTicketService supportTicketService;

    @Mock
    private TicketHistoryService ticketHistoryService;

    private CustomerSupportFeedbackServiceImpl feedbackService;

    @BeforeEach
    void setUp() {
        feedbackService = new CustomerSupportFeedbackServiceImpl(
                supportTicketService,
                ticketHistoryService,
                new ObjectMapper()
        );
        feedbackService.init();
    }

    @Test
    @DisplayName("Should return default preferences for a new user")
    void shouldReturnDefaultPreferences() {
        CustomerSupportPreferencesDto prefs = feedbackService.getPreferences(10L);

        assertThat(prefs).isNotNull();
        assertThat(prefs.getUserId()).isEqualTo(10L);
        assertThat(prefs.isEmailNotificationsEnabled()).isTrue();
        assertThat(prefs.isInAppNotificationsEnabled()).isTrue();
        assertThat(prefs.isFeedbackInvitationsEnabled()).isTrue();
        assertThat(prefs.getPreferredChannel()).isEqualTo("IN_APP");
        assertThat(prefs.isMandatorySecurityAlertsEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should update communication preferences successfully")
    void shouldUpdatePreferences() {
        UpdateCustomerSupportPreferencesRequest request = UpdateCustomerSupportPreferencesRequest.builder()
                .preferredChannel("EMAIL")
                .emailNotificationsEnabled(true)
                .inAppNotificationsEnabled(false)
                .feedbackInvitationsEnabled(false)
                .build();

        CustomerSupportPreferencesDto updated = feedbackService.updatePreferences(10L, request);

        assertThat(updated.getPreferredChannel()).isEqualTo("EMAIL");
        assertThat(updated.isInAppNotificationsEnabled()).isFalse();
        assertThat(updated.isFeedbackInvitationsEnabled()).isFalse();
        assertThat(updated.isMandatorySecurityAlertsEnabled()).isTrue();
    }

    @Test
    @DisplayName("Should reject invalid preferred communication channel")
    void shouldRejectInvalidPreferredChannel() {
        UpdateCustomerSupportPreferencesRequest request = UpdateCustomerSupportPreferencesRequest.builder()
                .preferredChannel("INVALID_CHANNEL")
                .build();

        assertThatThrownBy(() -> feedbackService.updatePreferences(10L, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("preferredChannel must be either 'IN_APP' or 'EMAIL'");
    }

    @Test
    @DisplayName("Should check eligibility for OPEN ticket and return ineligible")
    void shouldCheckEligibility_OpenTicket_Ineligible() {
        TicketDto openTicket = TicketDto.builder()
                .id(101L)
                .publicReference("HIRR-OPEN123")
                .status("OPEN")
                .requesterUserId(10L)
                .requesterEmail("user@example.com")
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-OPEN123"), any(), any(), anyBoolean(), any()))
                .thenReturn(openTicket);

        SupportFeedbackEligibilityDto eligibility = feedbackService.checkFeedbackEligibility("HIRR-OPEN123", 10L, "user@example.com", false);

        assertThat(eligibility.isEligible()).isFalse();
        assertThat(eligibility.isAlreadySubmitted()).isFalse();
        assertThat(eligibility.getIneligibleReason()).contains("resolved or closed");
    }

    @Test
    @DisplayName("Should check eligibility for non-requester user and return ineligible")
    void shouldCheckEligibility_NonRequester_Ineligible() {
        TicketDto resolvedTicket = TicketDto.builder()
                .id(102L)
                .publicReference("HIRR-RES123")
                .status("RESOLVED")
                .requesterUserId(10L)
                .requesterEmail("user@example.com")
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-RES123"), any(), any(), anyBoolean(), any()))
                .thenReturn(resolvedTicket);

        SupportFeedbackEligibilityDto eligibility = feedbackService.checkFeedbackEligibility("HIRR-RES123", 999L, "intruder@example.com", false);

        assertThat(eligibility.isEligible()).isFalse();
        assertThat(eligibility.getIneligibleReason()).contains("Only the ticket requester");
    }

    @Test
    @DisplayName("Should check eligibility for RESOLVED ticket and return eligible for requester")
    void shouldCheckEligibility_ResolvedTicket_Eligible() {
        TicketDto resolvedTicket = TicketDto.builder()
                .id(103L)
                .publicReference("HIRR-RES456")
                .status("RESOLVED")
                .requesterUserId(10L)
                .requesterEmail("user@example.com")
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-RES456"), any(), any(), anyBoolean(), any()))
                .thenReturn(resolvedTicket);

        SupportFeedbackEligibilityDto eligibility = feedbackService.checkFeedbackEligibility("HIRR-RES456", 10L, "user@example.com", false);

        assertThat(eligibility.isEligible()).isTrue();
        assertThat(eligibility.isAlreadySubmitted()).isFalse();
        assertThat(eligibility.getIneligibleReason()).isNull();
    }

    @Test
    @DisplayName("Should submit feedback successfully on RESOLVED ticket without modifying lifecycle state")
    void shouldSubmitFeedbackSuccessfully() {
        TicketDto resolvedTicket = TicketDto.builder()
                .id(104L)
                .publicReference("HIRR-RES789")
                .status("RESOLVED")
                .requesterUserId(10L)
                .requesterEmail("user@example.com")
                .requesterName("Alice Customer")
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-RES789"), any(), any(), anyBoolean(), any()))
                .thenReturn(resolvedTicket);

        SubmitSupportFeedbackRequest request = SubmitSupportFeedbackRequest.builder()
                .rating(5)
                .feedbackCategory("RESOLUTION_QUALITY")
                .comment("Support team resolved my inquiry within minutes. Fantastic service!")
                .build();

        SupportFeedbackRecordDto record = feedbackService.submitFeedback(
                "HIRR-RES789", request, 10L, "user@example.com", "Alice Customer", false, "127.0.0.1");

        assertThat(record).isNotNull();
        assertThat(record.getRating()).isEqualTo(5);
        assertThat(record.getRatingLabel()).isEqualTo("Very Satisfied");
        assertThat(record.getFeedbackCategory()).isEqualTo("RESOLUTION_QUALITY");
        assertThat(record.getComment()).contains("Fantastic service!");
        assertThat(record.getPublicReference()).isEqualTo("HIRR-RES789");

        // Verify lifecycle transition was NOT invoked (separation of concerns invariant)
        verify(supportTicketService, never()).transitionTicketStatus(anyString(), any(), any(), any(), anyBoolean(), any());

        // Verify history timeline event was logged
        verify(ticketHistoryService, times(1)).recordActivity(argThat(r ->
                "FEEDBACK_SUBMITTED".equals(r.getActivityType()) &&
                r.getSummary().contains("5/5")
        ));
    }

    @Test
    @DisplayName("Should reject feedback submission on active ticket")
    void shouldRejectFeedbackOnActiveTicket() {
        TicketDto inProgressTicket = TicketDto.builder()
                .id(105L)
                .publicReference("HIRR-INPROG")
                .status("IN_PROGRESS")
                .requesterUserId(10L)
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-INPROG"), any(), any(), anyBoolean(), any()))
                .thenReturn(inProgressTicket);

        SubmitSupportFeedbackRequest request = SubmitSupportFeedbackRequest.builder()
                .rating(4)
                .build();

        assertThatThrownBy(() -> feedbackService.submitFeedback(
                "HIRR-INPROG", request, 10L, "user@example.com", "Alice", false, "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("RESOLVED or CLOSED");
    }

    @Test
    @DisplayName("Should reject feedback submission by non-requester user")
    void shouldRejectFeedbackByNonRequester() {
        TicketDto resolvedTicket = TicketDto.builder()
                .id(106L)
                .publicReference("HIRR-RESOLV")
                .status("RESOLVED")
                .requesterUserId(10L)
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-RESOLV"), any(), any(), anyBoolean(), any()))
                .thenReturn(resolvedTicket);

        SubmitSupportFeedbackRequest request = SubmitSupportFeedbackRequest.builder()
                .rating(4)
                .build();

        assertThatThrownBy(() -> feedbackService.submitFeedback(
                "HIRR-RESOLV", request, 999L, "intruder@example.com", "Intruder", false, "127.0.0.1"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Only the ticket requester");
    }

    @Test
    @DisplayName("Should reject invalid ratings outside [1, 5]")
    void shouldRejectInvalidRatings() {
        SubmitSupportFeedbackRequest zeroRating = SubmitSupportFeedbackRequest.builder().rating(0).build();
        SubmitSupportFeedbackRequest sixRating = SubmitSupportFeedbackRequest.builder().rating(6).build();

        assertThatThrownBy(() -> feedbackService.submitFeedback(
                "HIRR-ANY", zeroRating, 10L, "user@example.com", "Alice", false, "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("between 1 and 5");

        assertThatThrownBy(() -> feedbackService.submitFeedback(
                "HIRR-ANY", sixRating, 10L, "user@example.com", "Alice", false, "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("between 1 and 5");
    }

    @Test
    @DisplayName("Should reject duplicate feedback submission on the same ticket")
    void shouldRejectDuplicateFeedbackSubmission() {
        TicketDto resolvedTicket = TicketDto.builder()
                .id(107L)
                .publicReference("HIRR-DUP123")
                .status("CLOSED")
                .requesterUserId(10L)
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-DUP123"), any(), any(), anyBoolean(), any()))
                .thenReturn(resolvedTicket);

        SubmitSupportFeedbackRequest request1 = SubmitSupportFeedbackRequest.builder()
                .rating(4)
                .comment("First review")
                .build();

        feedbackService.submitFeedback("HIRR-DUP123", request1, 10L, "user@example.com", "Alice", false, "127.0.0.1");

        SubmitSupportFeedbackRequest request2 = SubmitSupportFeedbackRequest.builder()
                .rating(2)
                .comment("Second review attempt")
                .build();

        assertThatThrownBy(() -> feedbackService.submitFeedback(
                "HIRR-DUP123", request2, 10L, "user@example.com", "Alice", false, "127.0.0.1"))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessageContaining("already been recorded");
    }

    @Test
    @DisplayName("Should return cached response when idempotency key is repeated")
    void shouldReturnCachedResponseForIdempotencyKey() {
        TicketDto resolvedTicket = TicketDto.builder()
                .id(108L)
                .publicReference("HIRR-IDEMP")
                .status("RESOLVED")
                .requesterUserId(10L)
                .build();

        when(supportTicketService.getTicketByReference(eq("HIRR-IDEMP"), any(), any(), anyBoolean(), any()))
                .thenReturn(resolvedTicket);

        SubmitSupportFeedbackRequest req = SubmitSupportFeedbackRequest.builder()
                .rating(5)
                .comment("Idempotent rating")
                .idempotencyKey("IDEMP-KEY-999")
                .build();

        SupportFeedbackRecordDto first = feedbackService.submitFeedback(
                "HIRR-IDEMP", req, 10L, "user@example.com", "Alice", false, "127.0.0.1");
        SupportFeedbackRecordDto second = feedbackService.submitFeedback(
                "HIRR-IDEMP", req, 10L, "user@example.com", "Alice", false, "127.0.0.1");

        assertThat(first.getFeedbackId()).isEqualTo(second.getFeedbackId());
        assertThat(second.getRating()).isEqualTo(5);
    }
}

