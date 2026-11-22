package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketAuditLogDto;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto;
import com.hyrrapp.modules.support.ticket.lifecycle.service.impl.TicketLifecycleServiceImpl;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Support Ticket Lifecycle Integration Tests")
class SupportTicketServiceLifecycleIntegrationTest {

    private SupportTicketServiceImpl ticketService;
    private TicketLifecycleServiceImpl lifecycleService;
    private SlaBreachDetectionService slaBreachDetectionService;

    @BeforeEach
    void setUp() {
        lifecycleService = new TicketLifecycleServiceImpl(null);
        lifecycleService.init();

        SupportAuthorizationService authorizationService = mock(SupportAuthorizationService.class);
        when(authorizationService.hasPermission(1L, "support.ticket.update")).thenReturn(true);
        when(authorizationService.hasPermission(1L, "PERM-SUPPORT-READ")).thenReturn(true);
        ticketService = new SupportTicketServiceImpl(authorizationService, null, null, null, null, lifecycleService);
        slaBreachDetectionService = mock(SlaBreachDetectionService.class);
        ticketService.setSlaBreachDetectionService(slaBreachDetectionService);
        ticketService.init();
    }

    @Test
    @DisplayName("Waiting and resumed statuses are sent to SLA clock coordination")
    void waitingTransitionsNotifySlaClockCoordinator() {
        TicketDto created = ticketService.createTicket(CreateTicketRequest.builder()
                .subject("Waiting state SLA synchronization")
                .description("Ensure that waiting for customer pauses active SLA clock progression.")
                .build(), 10L, "customer@acme.com", "Acme Admin", "127.0.0.1");

        TicketTransitionRequest waitRequest = TicketTransitionRequest.builder()
                .targetStatus("WAITING_FOR_CUSTOMER")
                .expectedCurrentStatus("OPEN")
                .expectedVersion(0L)
                .reason("Waiting for customer evidence")
                .build();
        ticketService.transitionTicketStatus(created.getPublicReference(), waitRequest, 1L,
                "agent@hyrrapp.com", true, "127.0.0.1");

        verify(slaBreachDetectionService).onTicketStatusChanged(eq(created.getPublicReference()),
                eq("WAITING_FOR_CUSTOMER"), any(), eq("agent@hyrrapp.com"), eq("Waiting for customer evidence"));

        TicketTransitionRequest resumeRequest = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .expectedCurrentStatus("WAITING_FOR_CUSTOMER")
                .expectedVersion(1L)
                .build();
        ticketService.transitionTicketStatus(created.getPublicReference(), resumeRequest, 10L,
                "customer@acme.com", false, "127.0.0.1");

        verify(slaBreachDetectionService).onTicketStatusChanged(eq(created.getPublicReference()),
                eq("IN_PROGRESS"), any(), eq("customer@acme.com"), eq(null));
    }

    @Test
    @DisplayName("End-to-end ticket lifecycle transition flow with optimistic concurrency and auditing")
    void fullTicketLifecycleTransitionFlow() {
        // 1. Create Ticket
        CreateTicketRequest createReq = CreateTicketRequest.builder()
                .subject("Payment gateway error on checkout")
                .description("Customer receiving 500 internal server error during credit card authorization.")
                .channel("WEB_PORTAL")
                .urgency("HIGH")
                .customerImpact("MULTIPLE_USERS")
                .build();

        TicketDto created = ticketService.createTicket(createReq, 10L, "customer@acme.com", "Acme Admin", "192.168.1.1");
        assertThat(created).isNotNull();
        assertThat(created.getStatus()).isEqualTo("OPEN");
        assertThat(created.getVersion()).isEqualTo(0L);

        String ref = created.getPublicReference();

        // 2. Fetch available transitions for Support Agent
        AvailableTransitionsResponse agentAvail = ticketService.getAvailableTransitions(ref, 1L, "agent@hyrrapp.com", true);
        assertThat(agentAvail.getCurrentStatus()).isEqualTo("OPEN");
        assertThat(agentAvail.isTerminal()).isFalse();
        assertThat(agentAvail.getAvailableTransitions()).extracting("toStatus")
                .contains("IN_PROGRESS", "WAITING_FOR_CUSTOMER", "WAITING_FOR_SUPPORT", "RESOLVED");

        // 3. Transition: OPEN -> IN_PROGRESS
        TicketTransitionRequest toInProgressReq = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .expectedCurrentStatus("OPEN")
                .expectedVersion(0L)
                .build();

        TicketTransitionResultDto res1 = ticketService.transitionTicketStatus(ref, toInProgressReq, 1L, "agent@hyrrapp.com", true, "10.0.0.1");
        assertThat(res1.getPreviousStatus()).isEqualTo("OPEN");
        assertThat(res1.getNewStatus()).isEqualTo("IN_PROGRESS");
        assertThat(res1.getVersion()).isEqualTo(1L);

        // Verify ticket state
        TicketDto ticketAfterStep1 = ticketService.getTicketByReference(ref, 1L, "agent@hyrrapp.com", true, "10.0.0.1");
        assertThat(ticketAfterStep1.getStatus()).isEqualTo("IN_PROGRESS");
        assertThat(ticketAfterStep1.getVersion()).isEqualTo(1L);

        // 4. Concurrency Conflict: Attempt transition with stale expectedVersion or stale expectedCurrentStatus
        TicketTransitionRequest staleReq = TicketTransitionRequest.builder()
                .targetStatus("WAITING_FOR_CUSTOMER")
                .expectedCurrentStatus("OPEN") // Stale! Current is IN_PROGRESS
                .expectedVersion(0L)          // Stale! Current is 1L
                .reason("Need customer logs")
                .build();

        assertThatThrownBy(() -> ticketService.transitionTicketStatus(ref, staleReq, 1L, "agent@hyrrapp.com", true, "10.0.0.1"))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        // 5. Transition: IN_PROGRESS -> WAITING_FOR_CUSTOMER (with valid version 1L and expected status)
        TicketTransitionRequest waitReq = TicketTransitionRequest.builder()
                .targetStatus("WAITING_FOR_CUSTOMER")
                .expectedCurrentStatus("IN_PROGRESS")
                .expectedVersion(1L)
                .reason("Please attach payment provider raw response error code")
                .build();

        TicketTransitionResultDto res2 = ticketService.transitionTicketStatus(ref, waitReq, 1L, "agent@hyrrapp.com", true, "10.0.0.1");
        assertThat(res2.getNewStatus()).isEqualTo("WAITING_FOR_CUSTOMER");
        assertThat(res2.getVersion()).isEqualTo(2L);

        TicketDto ticketAfterWait = ticketService.getTicketByReference(ref, 10L, "customer@acme.com", false, "192.168.1.1");
        assertThat(ticketAfterWait.getWaitingReason()).isEqualTo("Please attach payment provider raw response error code");

        // 6. Customer resumes ticket: WAITING_FOR_CUSTOMER -> IN_PROGRESS
        TicketTransitionRequest customerResumeReq = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .expectedCurrentStatus("WAITING_FOR_CUSTOMER")
                .expectedVersion(2L)
                .build();

        TicketTransitionResultDto res3 = ticketService.transitionTicketStatus(ref, customerResumeReq, 10L, "customer@acme.com", false, "192.168.1.1");
        assertThat(res3.getNewStatus()).isEqualTo("IN_PROGRESS");
        assertThat(res3.getVersion()).isEqualTo(3L);

        // 7. Transition: IN_PROGRESS -> RESOLVED (with resolutionSummary)
        TicketTransitionRequest resolveReq = TicketTransitionRequest.builder()
                .targetStatus("RESOLVED")
                .expectedCurrentStatus("IN_PROGRESS")
                .expectedVersion(3L)
                .resolutionSummary("Rotated expired webhook secret on merchant portal; confirmed authorization succeeds.")
                .build();

        TicketTransitionResultDto res4 = ticketService.transitionTicketStatus(ref, resolveReq, 1L, "agent@hyrrapp.com", true, "10.0.0.1");
        assertThat(res4.getNewStatus()).isEqualTo("RESOLVED");
        assertThat(res4.getVersion()).isEqualTo(4L);

        TicketDto ticketResolved = ticketService.getTicketByReference(ref, 10L, "customer@acme.com", false, "192.168.1.1");
        assertThat(ticketResolved.getResolvedAt()).isNotNull();
        assertThat(ticketResolved.getResolutionSummary()).contains("Rotated expired webhook secret");

        // 8. Customer confirms resolution: RESOLVED -> CLOSED
        TicketTransitionRequest closeReq = TicketTransitionRequest.builder()
                .targetStatus("CLOSED")
                .expectedCurrentStatus("RESOLVED")
                .expectedVersion(4L)
                .build();

        TicketTransitionResultDto res5 = ticketService.transitionTicketStatus(ref, closeReq, 10L, "customer@acme.com", false, "192.168.1.1");
        assertThat(res5.getNewStatus()).isEqualTo("CLOSED");
        assertThat(res5.getVersion()).isEqualTo(5L);
        assertThat(res5.isTerminal()).isTrue();

        TicketDto ticketClosed = ticketService.getTicketByReference(ref, 10L, "customer@acme.com", false, "192.168.1.1");
        assertThat(ticketClosed.getClosedAt()).isNotNull();

        // 9. Verify Audit Trail
        List<TicketAuditLogDto> audits = ticketService.getAudits(ref, 1L);
        assertThat(audits).isNotEmpty();
        assertThat(audits).extracting("action").contains("STATUS_TRANSITION");
    }

    @Test
    @DisplayName("Non-requester customer cannot transition other user's ticket")
    void nonRequesterCannotTransitionTicket() {
        CreateTicketRequest createReq = CreateTicketRequest.builder()
                .subject("Confidential executive account recovery")
                .description("Locked out")
                .channel("WEB_PORTAL")
                .build();

        TicketDto created = ticketService.createTicket(createReq, 20L, "user20@acme.com", "User Twenty", "127.0.0.1");

        TicketTransitionRequest req = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .build();

        // User 99 attempts to transition user 20's ticket
        assertThatThrownBy(() -> ticketService.transitionTicketStatus(created.getPublicReference(), req, 99L, "intruder@evil.com", false, "10.0.0.99"))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("You are not authorized to transition this ticket");
    }
}

