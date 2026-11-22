package com.hyrrapp.modules.support.authorization;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.entity.SupportPermission;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("SRUI-10 Support Backend API Authorization & Tenant Isolation Security Tests")
class SupportBackendAuthorizationSecurityTest {

    @Mock
    private SupportAuthorizationService authorizationService;

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportIdentityService identityService;

    @Mock
    private SupportTeamService teamService;

    private SupportSecurityEvaluator evaluator;

    private static final Long CUSTOMER_USER_ID = 100L;
    private static final Long OTHER_CUSTOMER_USER_ID = 101L;
    private static final Long AGENT_COMPANY_A_ID = 200L;
    private static final Long AUDITOR_USER_ID = 300L;
    private static final Long SPECIALIST_USER_ID = 400L;
    private static final Long ADMIN_USER_ID = 999L;

    private static final String COMPANY_A = "COMP-ALPHA";
    private static final String COMPANY_B = "COMP-BETA";
    private static final String TICKET_REF_A = "TICK-ALPHA-001";
    private static final String TICKET_REF_B = "TICK-BETA-001";

    @BeforeEach
    void setUp() {
        evaluator = new SupportSecurityEvaluator(authorizationService, ticketService, identityService, teamService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(Long userId, String email, String role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email(email)
                .authorities(List.of(new SimpleGrantedAuthority(role)))
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );
    }

    private void mockTicket(String ref, Long requesterId, String companyId) {
        TicketDto dto = TicketDto.builder()
                .publicReference(ref)
                .requesterUserId(requesterId)
                .companyId(companyId)
                .build();
        when(ticketService.findTicketByReference(ref)).thenReturn(Optional.of(dto));
    }

    private void mockUserCompanyAssignment(Long userId, String scopeType, String scopeId) {
        SupportRoleAssignmentDto assignment = SupportRoleAssignmentDto.builder()
                .userId(userId)
                .scopeType(scopeType)
                .scopeId(scopeId)
                .status("ACTIVE")
                .build();
        when(identityService.getAssignments("ACTIVE", null, null)).thenReturn(List.of(assignment));
    }

    // =========================================================================
    // 1. Authentication & Platform Admin Bypass Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Authentication & Admin Perimeter Tests")
    class AuthenticationAndPerimeterTests {

        @Test
        @DisplayName("Unauthenticated principal is denied access")
        void testUnauthenticatedAccessDenied() {
            SecurityContextHolder.clearContext();
            assertFalse(evaluator.hasPermission("support.ticket.read"));
            assertFalse(evaluator.canAccessTicket(TICKET_REF_A));
            assertFalse(evaluator.canModifyTicket(TICKET_REF_A));
            assertFalse(evaluator.canCloseTicket(TICKET_REF_A));
            assertFalse(evaluator.canReadInternalNotes(TICKET_REF_A));
            assertNull(evaluator.resolveUserCompanyScope(1L));
        }

        @Test
        @DisplayName("Platform Super Admin has global bypass across all evaluations")
        void testSuperAdminGlobalBypass() {
            authenticate(ADMIN_USER_ID, "admin@hyrrapp.com", "ROLE_SUPER_ADMIN");
            assertTrue(evaluator.hasPermission("support.ticket.read"));
            assertTrue(evaluator.hasPermission("support.ticket.update"));
            assertTrue(evaluator.canAccessTicket(TICKET_REF_A));
            assertTrue(evaluator.canModifyTicket(TICKET_REF_A));
            assertTrue(evaluator.canCloseTicket(TICKET_REF_A));
            assertTrue(evaluator.canAssignTicket(TICKET_REF_A));
            assertTrue(evaluator.canReadInternalNotes(TICKET_REF_A));
            assertTrue(evaluator.canCreateInternalNote(TICKET_REF_A));
            assertEquals("GLOBAL", evaluator.resolveUserCompanyScope(ADMIN_USER_ID));
        }
    }

    // =========================================================================
    // 2. Resource-Level Anti-IDOR Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Resource-Level Anti-IDOR Tests")
    class AntiIdorTests {

        @Test
        @DisplayName("Ticket resource checks fail closed when the ticket lookup service is unavailable")
        void ticketResourceChecksDenyWhenLookupServiceIsUnavailable() {
            authenticate(AGENT_COMPANY_A_ID, "agentA@companyA.com", "ROLE_SUPPORT_AGENT");
            evaluator = new SupportSecurityEvaluator(authorizationService, null, identityService, teamService);
            when(authorizationService.hasPermission(eq(AGENT_COMPANY_A_ID), anyString(), anyString(), nullable(String.class)))
                    .thenReturn(true);

            assertThrows(AccessDeniedException.class, () -> evaluator.canAccessTicket(TICKET_REF_A));
            assertThrows(AccessDeniedException.class, () -> evaluator.canModifyTicket(TICKET_REF_A));
            assertThrows(AccessDeniedException.class, () -> evaluator.canCloseTicket(TICKET_REF_A));
            assertThrows(AccessDeniedException.class, () -> evaluator.canAssignTicket(TICKET_REF_A));
            assertThrows(AccessDeniedException.class, () -> evaluator.canReadInternalNotes(TICKET_REF_A));
            assertThrows(AccessDeniedException.class, () -> evaluator.canCreateInternalNote(TICKET_REF_A));
            assertThrows(AccessDeniedException.class, () -> evaluator.canUploadAttachment(TICKET_REF_A));
        }

        @Test
        @DisplayName("Ticket resource checks deny when ticket lookup fails")
        void ticketResourceChecksDenyWhenLookupFails() {
            authenticate(CUSTOMER_USER_ID, "customer@example.com", "ROLE_USER");
            when(ticketService.findTicketByReference(TICKET_REF_A))
                    .thenThrow(new IllegalStateException("ticket store unavailable"));

            assertThrows(AccessDeniedException.class, () -> evaluator.canAccessTicket(TICKET_REF_A));
        }

        @Test
        @DisplayName("Customer can access their own ticket")
        void testCustomerAccessOwnTicketAllowed() {
            authenticate(CUSTOMER_USER_ID, "customer@example.com", "ROLE_USER");
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);

            assertTrue(evaluator.canAccessTicket(TICKET_REF_A));
        }

        @Test
        @DisplayName("Customer cannot access another customer's ticket (Anti-IDOR)")
        void testCustomerAccessOtherCustomerTicketDenied() {
            authenticate(OTHER_CUSTOMER_USER_ID, "other@example.com", "ROLE_USER");
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);

            assertFalse(evaluator.canAccessTicket(TICKET_REF_A));
        }

        @Test
        @DisplayName("Missing ticket reference never grants resource access")
        void testMissingTicketIsDenied() {
            authenticate(CUSTOMER_USER_ID, "customer@example.com", "ROLE_USER");
            when(ticketService.findTicketByReference("NON-EXISTENT")).thenReturn(Optional.empty());

            assertFalse(evaluator.canAccessTicket("NON-EXISTENT"));
            assertFalse(evaluator.canModifyTicket("NON-EXISTENT"));
            assertFalse(evaluator.canCloseTicket("NON-EXISTENT"));
        }
    }

    // =========================================================================
    // 3. Multi-Tenant Isolation Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Multi-Tenant Isolation Tests")
    class MultiTenantIsolationTests {

        @Test
        @DisplayName("Support Agent assigned to Company A can access Company A ticket")
        void testCompanyAgentAccessOwnCompanyTicketAllowed() {
            authenticate(AGENT_COMPANY_A_ID, "agentA@companyA.com", "ROLE_SUPPORT_AGENT");
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);
            mockUserCompanyAssignment(AGENT_COMPANY_A_ID, "COMPANY", COMPANY_A);
            when(authorizationService.hasPermission(AGENT_COMPANY_A_ID, "support.ticket.read", "GLOBAL", null)).thenReturn(true);

            assertTrue(evaluator.canAccessTicket(TICKET_REF_A));
        }

        @Test
        @DisplayName("Support Agent assigned to Company A CANNOT access Company B ticket (Tenant Isolation)")
        void testCompanyAgentAccessForeignCompanyTicketDenied() {
            authenticate(AGENT_COMPANY_A_ID, "agentA@companyA.com", "ROLE_SUPPORT_AGENT");
            mockTicket(TICKET_REF_B, OTHER_CUSTOMER_USER_ID, COMPANY_B);
            mockUserCompanyAssignment(AGENT_COMPANY_A_ID, "COMPANY", COMPANY_A);
            when(authorizationService.hasPermission(AGENT_COMPANY_A_ID, "support.ticket.read", "GLOBAL", null)).thenReturn(true);

            assertFalse(evaluator.canAccessTicket(TICKET_REF_B));
        }

        @Test
        @DisplayName("Global Support Agent can access both Company A and Company B tickets")
        void testGlobalAgentAccessAcrossTenantsAllowed() {
            Long globalAgentId = 250L;
            authenticate(globalAgentId, "globalagent@hyrrapp.com", "ROLE_SUPPORT_AGENT");
            mockTicket(TICKET_REF_B, OTHER_CUSTOMER_USER_ID, COMPANY_B);
            mockUserCompanyAssignment(globalAgentId, "GLOBAL", null);
            when(authorizationService.hasPermission(globalAgentId, "support.ticket.read", "GLOBAL", null)).thenReturn(true);

            assertTrue(evaluator.canAccessTicket(TICKET_REF_B));
        }
    }

    // =========================================================================
    // 4. Auditor Zero-Mutation Invariant Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Auditor Zero-Mutation Invariant Tests")
    class AuditorZeroMutationTests {

        @BeforeEach
        void setUpAuditor() {
            authenticate(AUDITOR_USER_ID, "auditor@hyrrapp.com", "ROLE_SUPPORT_AUDITOR");
        }

        @Test
        @DisplayName("Auditor is permitted read operations")
        void testAuditorReadOperationsAllowed() {
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);
            mockUserCompanyAssignment(AUDITOR_USER_ID, "GLOBAL", null);
            when(authorizationService.hasPermission(AUDITOR_USER_ID, "support.audit.read", "GLOBAL", null)).thenReturn(true);
            when(authorizationService.hasPermission(AUDITOR_USER_ID, "support.identity.read", "GLOBAL", null)).thenReturn(true);
            when(authorizationService.hasPermission(AUDITOR_USER_ID, "support.internal_note.read", "GLOBAL", null)).thenReturn(true);

            assertTrue(evaluator.canReadAudits());
            assertTrue(evaluator.canReadTeams());
            assertTrue(evaluator.canReadIdentity());
            assertTrue(evaluator.canReadInternalNotes(TICKET_REF_A));
        }

        @Test
        @DisplayName("Auditor is strictly denied mutation operations")
        void testAuditorMutationOperationsDenied() {
            assertFalse(evaluator.canModifyTicket(TICKET_REF_A));
            assertFalse(evaluator.canCloseTicket(TICKET_REF_A));
            assertFalse(evaluator.canAssignTicket(TICKET_REF_A));
            assertFalse(evaluator.canCreateInternalNote(TICKET_REF_A));
            assertFalse(evaluator.canUploadAttachment(TICKET_REF_A));
            assertFalse(evaluator.canManageTeams());
            assertFalse(evaluator.canManageIdentity());
            assertFalse(evaluator.canManageAuthorization());
            assertFalse(evaluator.canManageQueues());
            assertFalse(evaluator.canManageRoutingRules());
        }

        @Test
        @DisplayName("Auditor fails closed on hasPermission for any mutation permission")
        void testAuditorFailsClosedOnMutationPermission() {
            assertFalse(evaluator.hasPermission("support.ticket.update"));
            assertFalse(evaluator.hasPermission("support.ticket.assign"));
            assertFalse(evaluator.hasPermission(SupportPermission.TICKET_UPDATE));
            verify(authorizationService, never()).hasPermission(eq(AUDITOR_USER_ID), eq("support.ticket.update"), any(), any());
        }
    }

    // =========================================================================
    // 5. Customer Internal Notes Confidentiality Boundary Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Customer Internal Notes Confidentiality Tests")
    class CustomerInternalNotesTests {

        @Test
        @DisplayName("Customer is strictly denied reading internal notes even on own ticket")
        void testCustomerReadInternalNotesDenied() {
            authenticate(CUSTOMER_USER_ID, "customer@example.com", "ROLE_USER");
            assertFalse(evaluator.canReadInternalNotes(TICKET_REF_A));
        }

        @Test
        @DisplayName("Customer is strictly denied creating internal notes on own ticket")
        void testCustomerCreateInternalNotesDenied() {
            authenticate(CUSTOMER_USER_ID, "customer@example.com", "ROLE_USER");
            assertFalse(evaluator.canCreateInternalNote(TICKET_REF_A));
        }

        @Test
        @DisplayName("Support Agent can read and create internal notes within company scope")
        void testSupportAgentInternalNotesAllowedWithinScope() {
            authenticate(AGENT_COMPANY_A_ID, "agentA@companyA.com", "ROLE_SUPPORT_AGENT");
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);
            mockUserCompanyAssignment(AGENT_COMPANY_A_ID, "COMPANY", COMPANY_A);
            when(authorizationService.hasPermission(AGENT_COMPANY_A_ID, "support.internal_note.read", "GLOBAL", null)).thenReturn(true);
            when(authorizationService.hasPermission(AGENT_COMPANY_A_ID, "support.internal_note.create", "GLOBAL", null)).thenReturn(true);

            assertTrue(evaluator.canReadInternalNotes(TICKET_REF_A));
            assertTrue(evaluator.canCreateInternalNote(TICKET_REF_A));
        }
    }

    // =========================================================================
    // 6. Ticket Closing Authority Tests
    // =========================================================================
    @Nested
    @DisplayName("6. Ticket Closing Authority Tests")
    class TicketClosingAuthorityTests {

        @Test
        @DisplayName("Customer can close their own ticket")
        void testCustomerCanCloseOwnTicket() {
            authenticate(CUSTOMER_USER_ID, "customer@example.com", "ROLE_USER");
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);

            assertTrue(evaluator.canCloseTicket(TICKET_REF_A));
        }

        @Test
        @DisplayName("SUPPORT_AGENT cannot close tickets (missing support.ticket.close permission)")
        void testSupportAgentCannotCloseTicket() {
            authenticate(AGENT_COMPANY_A_ID, "agentA@companyA.com", "ROLE_SUPPORT_AGENT");
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);
            when(authorizationService.hasPermission(AGENT_COMPANY_A_ID, "support.ticket.close", "GLOBAL", null)).thenReturn(false);

            assertFalse(evaluator.canCloseTicket(TICKET_REF_A));
        }

        @Test
        @DisplayName("SUPPORT_SPECIALIST with permission can close ticket within scope")
        void testSpecialistCanCloseTicketWithinScope() {
            authenticate(SPECIALIST_USER_ID, "spec@companyA.com", "ROLE_SUPPORT_SPECIALIST");
            mockTicket(TICKET_REF_A, CUSTOMER_USER_ID, COMPANY_A);
            mockUserCompanyAssignment(SPECIALIST_USER_ID, "COMPANY", COMPANY_A);
            when(authorizationService.hasPermission(SPECIALIST_USER_ID, "support.ticket.close", "GLOBAL", null)).thenReturn(true);

            assertTrue(evaluator.canCloseTicket(TICKET_REF_A));
        }
    }
}
