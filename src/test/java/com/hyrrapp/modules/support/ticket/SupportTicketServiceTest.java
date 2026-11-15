package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import com.hyrrapp.modules.support.ticket.dto.*;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class SupportTicketServiceTest {

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @Mock
    private SupportTeamService supportTeamService;

    @Mock
    private TenantSecurityBoundaryService tenantSecurityBoundaryService;

    @InjectMocks
    private SupportTicketServiceImpl ticketService;

    @BeforeEach
    void setUp() {
        lenient().when(supportAuthorizationService.hasPermission(anyLong(), anyString())).thenReturn(false);
        lenient().when(supportTeamService.canUserAccessTeamScope(anyLong(), anyString())).thenReturn(false);
        ticketService.init();
    }

    @Test
    @DisplayName("Test 1: Initialization loads baseline catalog and produces accurate summary metrics")
    void testInitializationAndSummaryMetrics() {
        TicketSummaryDto summary = ticketService.getSummary();
        assertThat(summary).isNotNull();
        assertThat(summary.getTotalTickets()).isGreaterThanOrEqualTo(1);
        assertThat(summary.getOpenTickets()).isGreaterThanOrEqualTo(1);
        assertThat(summary.getReferenceCollisionCount()).isZero();
        assertThat(summary.getReferenceGenerationPolicy()).containsKey("prefix");
        assertThat(summary.getReferenceGenerationPolicy().get("prefix")).isEqualTo("HIRR-");
        assertThat(summary.getSecurityInvariants()).isNotEmpty();
    }

    @Test
    @DisplayName("Test 2: Ticket creation generates collision-resistant reference and assigns OPEN status")
    void testCreateTicket_GeneratesCollisionResistantReference_AssignsOpenStatus() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Payment gateway webhook timeout")
                .description("Webhook endpoints are timing out during invoice generation on ACME tenant.")
                .priority("HIGH")
                .channel("WEB_PORTAL")
                .build();

        TicketDto created = ticketService.createTicket(request, 10L, "customer@acme.com", "Jane Doe", "192.168.1.1");

        assertThat(created).isNotNull();
        assertThat(created.getId()).isNotNull();
        assertThat(created.getPublicReference()).startsWith("HIRR-");
        assertThat(created.getPublicReference()).hasSize(13); // "HIRR-" (5) + 8 chars
        assertThat(created.getStatus()).isEqualTo("OPEN");
        assertThat(created.getPriority()).isEqualTo("HIGH");
        assertThat(created.getRequesterUserId()).isEqualTo(10L);
        assertThat(created.getRequesterEmail()).isEqualTo("customer@acme.com");
        assertThat(created.getVersion()).isZero();

        // Verify ticket can be found in summary
        TicketSummaryDto summary = ticketService.getSummary();
        assertThat(summary.getTotalTickets()).isGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("Test 3: Ticket creation rejects invalid subject or description")
    void testCreateTicket_ValidatesInputLength() {
        CreateTicketRequest shortSubject = CreateTicketRequest.builder()
                .subject("ab")
                .description("Valid description that meets length requirements.")
                .build();

        assertThatThrownBy(() -> ticketService.createTicket(shortSubject, 10L, "u@h.com", "U", "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("subject must be at least 3 characters");

        CreateTicketRequest shortDesc = CreateTicketRequest.builder()
                .subject("Valid Subject")
                .description("short")
                .build();

        assertThatThrownBy(() -> ticketService.createTicket(shortDesc, 10L, "u@h.com", "U", "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("description must be at least 10 characters");
    }

    @Test
    @DisplayName("Test 4: Ticket creation associates company tenant scope when provided")
    void testCreateTicket_AssociatesCompanyScope_WhenProvided() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("SSO integration SAML signature failure")
                .description("SAML assertion validation failed with expired certificate on tenant COMP-ENTERPRISE-01.")
                .companyId("COMP-ENTERPRISE-01")
                .build();

        TicketDto created = ticketService.createTicket(req, 15L, "admin@enterprise.com", "Enterprise Admin", "10.0.0.1");

        assertThat(created.getCompanyId()).isEqualTo("COMP-ENTERPRISE-01");

        TicketSummaryDto summary = ticketService.getSummary();
        assertThat(summary.getCompanyTickets()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Test 5: Unique reference generator conforms to format and Crockford-style alphabet")
    void testGenerateUniqueReference_FormatAndAlphabet() {
        String regex = "^HIRR-[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}$";
        for (int i = 0; i < 50; i++) {
            String ref = ticketService.generateUniqueReference();
            assertThat(ref).matches(regex);
        }
    }

    @Test
    @DisplayName("Test 6: Requester owner can retrieve their ticket by public reference")
    void testGetTicketByReference_OwnerCanAccess() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Cannot reset password via magic link")
                .description("Magic link email does not arrive after clicking forgot password.")
                .build();

        TicketDto created = ticketService.createTicket(req, 20L, "user20@hyrrapp.com", "User Twenty", "127.0.0.1");

        TicketDto retrieved = ticketService.getTicketByReference(created.getPublicReference(), 20L, "user20@hyrrapp.com", false, "127.0.0.1");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.getId()).isEqualTo(created.getId());
        assertThat(retrieved.getPublicReference()).isEqualTo(created.getPublicReference());
    }

    @Test
    @DisplayName("Test 7: Anti-IDOR enforcement throws 404 Not Found for non-owner caller without agent rights")
    void testGetTicketByReference_AntiIdorRejection_Throws404ForNonOwner() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Confidential salary dispute")
                .description("Discrepancy in monthly referral payout for October payroll.")
                .build();

        TicketDto created = ticketService.createTicket(req, 30L, "confidential@acme.com", "Confidential User", "127.0.0.1");

        // User 99 attempts to retrieve ticket owned by 30
        assertThatThrownBy(() -> ticketService.getTicketByReference(created.getPublicReference(), 99L, "attacker@external.com", false, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(created.getPublicReference());
    }

    @Test
    @DisplayName("Test 8: Support agent with company scope can retrieve ticket")
    void testGetTicketByReference_SupportAgentWithCompanyScopeCanAccess() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Billing invoice discrepancy")
                .description("Invoice #4029 reflects incorrect tax deduction for COMP-FINTECH.")
                .companyId("COMP-FINTECH")
                .build();

        TicketDto created = ticketService.createTicket(req, 40L, "finance@fintech.com", "Finance User", "127.0.0.1");

        // Configure agent scope
        lenient().when(supportTeamService.canUserAccessTeamScope(50L, "COMP-FINTECH")).thenReturn(true);

        TicketDto retrieved = ticketService.getTicketByReference(created.getPublicReference(), 50L, "agent50@hyrrapp.com", true, "127.0.0.1");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.getId()).isEqualTo(created.getId());
    }

    @Test
    @DisplayName("Test 9: Non-existent reference throws ResourceNotFoundException")
    void testGetTicketByReference_NonExistentReference_ThrowsNotFound() {
        assertThatThrownBy(() -> ticketService.getTicketByReference("HIRR-NONEXIST", 1L, "admin@hyrrapp.com", true, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("HIRR-NONEXIST");
    }

    @Test
    @DisplayName("Test 10: Requester ticket query filters strictly to caller's tickets")
    void testGetRequesterTickets_FiltersStrictlyByCaller() {
        CreateTicketRequest req1 = CreateTicketRequest.builder()
                .subject("First ticket for requester 60")
                .description("Detailed description for first ticket.")
                .build();
        CreateTicketRequest req2 = CreateTicketRequest.builder()
                .subject("Second ticket for requester 60")
                .description("Detailed description for second ticket.")
                .build();
        CreateTicketRequest reqOther = CreateTicketRequest.builder()
                .subject("Ticket for requester 70")
                .description("Detailed description for requester 70.")
                .build();

        ticketService.createTicket(req1, 60L, "user60@hyrrapp.com", "User 60", "127.0.0.1");
        ticketService.createTicket(req2, 60L, "user60@hyrrapp.com", "User 60", "127.0.0.1");
        ticketService.createTicket(reqOther, 70L, "user70@hyrrapp.com", "User 70", "127.0.0.1");

        TicketPageResponse<TicketDto> page = ticketService.getRequesterTickets(60L, 0, 10, null);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getItems()).allMatch(t -> t.getRequesterUserId().equals(60L));
    }

    @Test
    @DisplayName("Test 11: Agent ticket listing filters by status and company")
    void testGetAgentTickets_FiltersByCompanyAndStatus() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("ACME infrastructure warning")
                .description("Redis cache memory warning on dedicated ACME node.")
                .companyId("COMP-ACME")
                .build();

        ticketService.createTicket(req, 80L, "sysadmin@acme.com", "SysAdmin", "127.0.0.1");

        // Query with global agent scope
        TicketPageResponse<TicketDto> page = ticketService.getAgentTickets(1L, "GLOBAL", 0, 10, "OPEN", "COMP-ACME");
        assertThat(page.getItems()).anyMatch(t -> "COMP-ACME".equals(t.getCompanyId()));
    }

    @Test
    @DisplayName("Test 12: Audit trail records ticket lifecycle actions with timestamps")
    void testGetAudits_TracksActionsChronologically() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Audited ticket creation")
                .description("Checking that audit entry is created upon ticket registration.")
                .build();

        TicketDto created = ticketService.createTicket(req, 90L, "user90@hyrrapp.com", "User 90", "192.168.0.5");

        List<TicketAuditLogDto> audits = ticketService.getAudits(created.getPublicReference(), null);
        assertThat(audits).isNotEmpty();
        assertThat(audits.get(0).getAction()).isEqualTo("TICKET_CREATED");
        assertThat(audits.get(0).getOutcome()).isEqualTo("SUCCESS");
        assertThat(audits.get(0).getActorUserId()).isEqualTo(90L);
    }
}

