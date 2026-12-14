package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.SupportCompanyMembershipService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import com.hyrrapp.modules.support.ticket.classification.service.impl.TicketClassificationServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class SupportTicketServiceClassificationTest {

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @Mock
    private SupportTeamService supportTeamService;

    @Mock
    private TenantSecurityBoundaryService tenantSecurityBoundaryService;

    private TicketClassificationServiceImpl classificationService;
    private SupportTicketServiceImpl ticketService;

    @BeforeEach
    void setUp() {
        lenient().when(supportAuthorizationService.hasPermission(anyLong(), anyString())).thenReturn(false);
        lenient().when(supportTeamService.canUserAccessTeamScope(anyLong(), anyString())).thenReturn(false);

        classificationService = new TicketClassificationServiceImpl();
        classificationService.init();

        ticketService = new SupportTicketServiceImpl(
                supportAuthorizationService,
                supportTeamService,
                tenantSecurityBoundaryService,
                classificationService
        );
        ticketService.setSupportCompanyMembershipService(org.mockito.Mockito.mock(SupportCompanyMembershipService.class));
        ticketService.init();
    }

    @Test
    @DisplayName("Test 1: Ticket creation succeeds with valid Category, Subcategory, Tags, and Custom Fields")
    void testCreateTicket_WithValidClassificationAndCustomFields() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Disputed invoice tax deduction")
                .description("Detailed explanation of incorrect sales tax charged on October subscription.")
                .companyId("COMP-ACME-CORP")
                .priority("HIGH")
                .channel("WEB_PORTAL")
                .categoryId(6L) // PAYMENTS_SUBSCRIPTIONS
                .subcategoryId(13L) // INVOICE_REQUEST
                .tags(List.of("payment-failure", "billing-dispute"))
                .customFields(Map.of(
                        "deployment_env", "PROD",
                        "invoice_number", "INV-2026-8812",
                        "affected_amount", 1250.00,
                        "is_urgent_billing", true
                ))
                .build();

        TicketDto created = ticketService.createTicket(request, 100L, "customer@acme.com", "Acme Admin", "192.168.1.10");

        assertThat(created).isNotNull();
        assertThat(created.getId()).isNotNull();
        assertThat(created.getPublicReference()).startsWith("HIRR-");
        assertThat(created.getCategoryId()).isEqualTo(6L);
        assertThat(created.getCategoryCode()).isEqualTo("PAYMENTS_SUBSCRIPTIONS");
        assertThat(created.getCategoryName()).isEqualTo("Payments & Subscriptions");
        assertThat(created.getSubcategoryId()).isEqualTo(13L);
        assertThat(created.getSubcategoryCode()).isEqualTo("INVOICE_REQUEST");
        assertThat(created.getSubcategoryName()).isEqualTo("Invoice Request");
        assertThat(created.getTags()).containsExactly("payment-failure", "billing-dispute");
        assertThat(created.getCustomFields()).hasSize(4);
    }

    @Test
    @DisplayName("Test 2: Ticket creation fails when Subcategory does not belong to Category")
    void testCreateTicket_FailsOnSubcategoryMismatch() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Invalid hierarchy ticket")
                .description("Attempting to pair Category 1 with Subcategory 13.")
                .categoryId(1L) // ACCOUNT_PROFILE
                .subcategoryId(13L) // INVOICE_REQUEST (belongs to Category 6)
                .build();

        assertThatThrownBy(() -> ticketService.createTicket(request, 100L, "c@acme.com", "Admin", "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not belong to category");
    }

    @Test
    @DisplayName("Test 3: Ticket creation fails when unknown Tag is provided")
    void testCreateTicket_FailsOnUnknownTag() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Invalid tag ticket")
                .description("Providing unknown tag key in request.")
                .tags(List.of("non-existent-tag-123"))
                .build();

        assertThatThrownBy(() -> ticketService.createTicket(request, 100L, "c@acme.com", "Admin", "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not a recognized support tag");
    }

    @Test
    @DisplayName("Test 4: Ticket creation fails when Custom Field value fails numeric constraint")
    void testCreateTicket_FailsOnCustomFieldConstraintViolation() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Negative amount dispute")
                .description("Supplying negative monetary amount.")
                .categoryId(6L)
                .customFields(Map.of("affected_amount", -100.00))
                .build();

        assertThatThrownBy(() -> ticketService.createTicket(request, 100L, "c@acme.com", "Admin", "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cannot be less than 0.0");
    }

    @Test
    @DisplayName("Test 5: Backward compatibility: Ticket creation succeeds without classification (Module 21 baseline)")
    void testCreateTicket_BackwardCompatibility_WithoutClassification() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Standard unclassified ticket")
                .description("Ticket submitted without category or tags, maintaining Module 21 compatibility.")
                .build();

        TicketDto created = ticketService.createTicket(request, 105L, "user@test.com", "User", "127.0.0.1");

        assertThat(created).isNotNull();
        assertThat(created.getCategoryId()).isNull();
        assertThat(created.getSubcategoryId()).isNull();
        assertThat(created.getTags()).isEmpty();
        assertThat(created.getCustomFields()).isEmpty();
    }
}

