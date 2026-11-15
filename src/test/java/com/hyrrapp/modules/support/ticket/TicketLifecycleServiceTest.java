package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.service.impl.TicketLifecycleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Ticket Lifecycle State Machine Service Tests")
class TicketLifecycleServiceTest {

    private TicketLifecycleServiceImpl lifecycleService;

    @BeforeEach
    void setUp() {
        lifecycleService = new TicketLifecycleServiceImpl(null);
        lifecycleService.init();
    }

    @Test
    @DisplayName("Summary loads all 6 statuses, 14 transitions, and security invariants")
    void summaryLoadsStatusesAndTransitions() {
        LifecycleSummaryDto summary = lifecycleService.getSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getTotalStatuses()).isEqualTo(6);
        assertThat(summary.getTotalTransitions()).isEqualTo(14);
        assertThat(summary.getTerminalStatuses()).isEqualTo(1);
        assertThat(summary.getActiveStatuses()).isEqualTo(6);
        assertThat(summary.getActiveTransitions()).isEqualTo(14);
        assertThat(summary.getSecurityInvariants()).isNotEmpty();
    }

    @Test
    @DisplayName("Status definitions retrieved in correct rank order")
    void statusDefinitionsRankOrder() {
        List<StatusDefinitionDto> statuses = lifecycleService.getStatusDefinitions();

        assertThat(statuses).hasSize(6);
        assertThat(statuses.get(0).getCode()).isEqualTo("OPEN");
        assertThat(statuses.get(1).getCode()).isEqualTo("IN_PROGRESS");
        assertThat(statuses.get(2).getCode()).isEqualTo("WAITING_FOR_CUSTOMER");
        assertThat(statuses.get(3).getCode()).isEqualTo("WAITING_FOR_SUPPORT");
        assertThat(statuses.get(4).getCode()).isEqualTo("RESOLVED");
        assertThat(statuses.get(5).getCode()).isEqualTo("CLOSED");
        assertThat(statuses.get(5).isTerminal()).isTrue();
    }

    @Test
    @DisplayName("Get individual status by code (case-insensitive)")
    void getStatusByCode() {
        StatusDefinitionDto open = lifecycleService.getStatusDefinition("open");
        assertThat(open).isNotNull();
        assertThat(open.getCode()).isEqualTo("OPEN");
        assertThat(open.getDisplayColor()).isEqualTo("#3B82F6");

        StatusDefinitionDto closed = lifecycleService.getStatusDefinition("CLOSED");
        assertThat(closed).isNotNull();
        assertThat(closed.isTerminal()).isTrue();
    }

    @Test
    @DisplayName("Allowed transitions retrieved and contains key transitions")
    void allowedTransitionsRetrieval() {
        List<AllowedTransitionDto> transitions = lifecycleService.getAllowedTransitions();

        assertThat(transitions).hasSize(14);
        assertThat(transitions).anyMatch(t -> "OPEN_TO_IN_PROGRESS".equals(t.getTransitionKey()));
        assertThat(transitions).anyMatch(t -> "RESOLVED_TO_CLOSED".equals(t.getTransitionKey()));
        assertThat(transitions).anyMatch(t -> "WAITING_FOR_CUSTOMER_TO_IN_PROGRESS".equals(t.getTransitionKey()));
    }

    @Test
    @DisplayName("Allowed transition lookup by fromStatus and toStatus")
    void getAllowedTransitionLookup() {
        AllowedTransitionDto trans = lifecycleService.getAllowedTransition("OPEN", "IN_PROGRESS");
        assertThat(trans).isNotNull();
        assertThat(trans.getTransitionKey()).isEqualTo("OPEN_TO_IN_PROGRESS");
        assertThat(trans.isRequiresReason()).isFalse();

        AllowedTransitionDto invalid = lifecycleService.getAllowedTransition("OPEN", "CLOSED");
        assertThat(invalid).isNull();
    }

    @Test
    @DisplayName("Validate transition: Valid OPEN -> IN_PROGRESS succeeds for support agent")
    void validOpenToInProgress() {
        TicketTransitionRequest request = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .build();

        lifecycleService.validateTransition("OPEN", "IN_PROGRESS", true, false, request);
    }

    @Test
    @DisplayName("Validate transition: Rejects transition to same status")
    void rejectSameStatus() {
        TicketTransitionRequest request = TicketTransitionRequest.builder()
                .targetStatus("OPEN")
                .build();

        assertThatThrownBy(() -> lifecycleService.validateTransition("OPEN", "OPEN", true, false, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Same-status transition is not allowed");
    }

    @Test
    @DisplayName("Validate transition: Rejects illegal leap from OPEN to CLOSED")
    void rejectIllegalLeap() {
        TicketTransitionRequest request = TicketTransitionRequest.builder()
                .targetStatus("CLOSED")
                .build();

        assertThatThrownBy(() -> lifecycleService.validateTransition("OPEN", "CLOSED", true, false, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not permitted by lifecycle policy");
    }

    @Test
    @DisplayName("Validate transition: WAITING states require non-empty reason")
    void waitingStateRequiresReason() {
        TicketTransitionRequest requestNoReason = TicketTransitionRequest.builder()
                .targetStatus("WAITING_FOR_CUSTOMER")
                .build();

        assertThatThrownBy(() -> lifecycleService.validateTransition("OPEN", "WAITING_FOR_CUSTOMER", true, false, requestNoReason))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("requires a mandatory reason");

        TicketTransitionRequest requestWithReason = TicketTransitionRequest.builder()
                .targetStatus("WAITING_FOR_CUSTOMER")
                .reason("Need customer log files for session #1234")
                .build();

        lifecycleService.validateTransition("OPEN", "WAITING_FOR_CUSTOMER", true, false, requestWithReason);
    }

    @Test
    @DisplayName("Validate transition: RESOLVED state requires resolutionSummary")
    void resolvedRequiresResolutionSummary() {
        TicketTransitionRequest requestNoSummary = TicketTransitionRequest.builder()
                .targetStatus("RESOLVED")
                .build();

        assertThatThrownBy(() -> lifecycleService.validateTransition("IN_PROGRESS", "RESOLVED", true, false, requestNoSummary))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("requires a documented resolutionSummary");

        TicketTransitionRequest requestWithSummary = TicketTransitionRequest.builder()
                .targetStatus("RESOLVED")
                .resolutionSummary("Updated reverse proxy timeout to 60s and verified healthy.")
                .build();

        lifecycleService.validateTransition("IN_PROGRESS", "RESOLVED", true, false, requestWithSummary);
    }

    @Test
    @DisplayName("Validate transition: Role gating prevents customer from moving OPEN to IN_PROGRESS")
    void roleGatingCustomerForbidden() {
        TicketTransitionRequest request = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .build();

        assertThatThrownBy(() -> lifecycleService.validateTransition("OPEN", "IN_PROGRESS", false, false, request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Customer is not authorized");
    }

    @Test
    @DisplayName("Validate transition: Customer is authorized for WAITING_FOR_CUSTOMER -> IN_PROGRESS and RESOLVED -> CLOSED")
    void customerPermittedTransitions() {
        TicketTransitionRequest requestResume = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .build();
        lifecycleService.validateTransition("WAITING_FOR_CUSTOMER", "IN_PROGRESS", false, false, requestResume);

        TicketTransitionRequest requestClose = TicketTransitionRequest.builder()
                .targetStatus("CLOSED")
                .build();
        lifecycleService.validateTransition("RESOLVED", "CLOSED", false, false, requestClose);
    }

    @Test
    @DisplayName("Validate transition: Terminal CLOSED ticket cannot be transitioned without admin override")
    void closedTerminalProtection() {
        TicketTransitionRequest request = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .reason("Reopening ticket")
                .build();

        assertThatThrownBy(() -> lifecycleService.validateTransition("CLOSED", "IN_PROGRESS", true, false, request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("terminal CLOSED state");

        // Admin override without reason fails
        TicketTransitionRequest adminNoReason = TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS")
                .adminOverride(true)
                .build();
        assertThatThrownBy(() -> lifecycleService.validateTransition("CLOSED", "IN_PROGRESS", true, true, adminNoReason))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("requires a documented justification reason");

        // Admin override with reason and transition rule
        // (If CLOSED_TO_IN_PROGRESS transition is created or allowed)
    }

    @Test
    @DisplayName("Available transitions for status filters by actor role")
    void availableTransitionsForStatus() {
        List<AllowedTransitionDto> agentTransitions = lifecycleService.getAvailableTransitionsForStatus("OPEN", true, false);
        assertThat(agentTransitions).hasSize(4); // IN_PROGRESS, WAITING_FOR_CUSTOMER, WAITING_FOR_SUPPORT, RESOLVED

        List<AllowedTransitionDto> customerTransitions = lifecycleService.getAvailableTransitionsForStatus("OPEN", false, false);
        assertThat(customerTransitions).isEmpty();

        List<AllowedTransitionDto> customerWaitingTransitions = lifecycleService.getAvailableTransitionsForStatus("WAITING_FOR_CUSTOMER", false, false);
        assertThat(customerWaitingTransitions).hasSize(1);
        assertThat(customerWaitingTransitions.get(0).getToStatus()).isEqualTo("IN_PROGRESS");
    }

    @Test
    @DisplayName("Admin can create new status definition")
    void createStatusDefinition() {
        CreateStatusDefinitionRequest req = CreateStatusDefinitionRequest.builder()
                .code("PENDING_VENDOR")
                .name("Pending Vendor")
                .description("Waiting for 3rd party vendor reply")
                .isTerminal(false)
                .displayColor("#a855f7")
                .rankOrder(7)
                .isActive(true)
                .build();

        StatusDefinitionDto created = lifecycleService.createStatusDefinition(req);
        assertThat(created).isNotNull();
        assertThat(created.getCode()).isEqualTo("PENDING_VENDOR");

        StatusDefinitionDto retrieved = lifecycleService.getStatusDefinition("PENDING_VENDOR");
        assertThat(retrieved).isNotNull();
    }

    @Test
    @DisplayName("Admin can create new allowed transition")
    void createAllowedTransition() {
        CreateAllowedTransitionRequest req = CreateAllowedTransitionRequest.builder()
                .transitionKey("WAITING_FOR_CUSTOMER_TO_WAITING_FOR_SUPPORT")
                .fromStatus("WAITING_FOR_CUSTOMER")
                .toStatus("WAITING_FOR_SUPPORT")
                .allowedRoles(List.of("SUPPORT_AGENT", "ADMIN"))
                .requiresReason(true)
                .requiresResolutionSummary(false)
                .description("Customer info revealed internal dependency")
                .isActive(true)
                .build();

        AllowedTransitionDto created = lifecycleService.createAllowedTransition(req);
        assertThat(created).isNotNull();
        assertThat(created.getTransitionKey()).isEqualTo("WAITING_FOR_CUSTOMER_TO_WAITING_FOR_SUPPORT");
    }
}

