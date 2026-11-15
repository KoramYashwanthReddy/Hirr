package com.hyrrapp.modules.support.reply;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.reply.placeholder.ContextualPlaceholderEngine;
import com.hyrrapp.modules.support.reply.placeholder.ContextualPlaceholderEngineImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Module 39: Contextual Placeholder Engine Tests")
class ContextualPlaceholderEngineTest {

    private ContextualPlaceholderEngine engine;

    @BeforeEach
    void setUp() {
        engine = new ContextualPlaceholderEngineImpl();
    }

    @Test
    @DisplayName("Successfully resolve all allowlisted contextual placeholders with full ticket and agent context")
    void testResolveAllAllowlistedTokens() {
        TicketDto ticket = TicketDto.builder()
                .publicReference("HIRR-TEST-1001")
                .subject("Unable to access workspace")
                .status("IN_PROGRESS")
                .priority("HIGH")
                .categoryName("Account Access")
                .requesterName("Jane Doe")
                .requesterEmail("jane.doe@example.com")
                .companyId("COMP-ACME")
                .assignedQueueName("General Intake")
                .build();

        UserPrincipal agent = UserPrincipal.builder()
                .id(99L)
                .firstName("John")
                .lastName("Smith")
                .email("john.smith@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        String template = "Hello {{requester.firstName}},\n\n" +
                "Thank you for contacting {{company.name}} support regarding ticket {{ticket.reference}} ({{ticket.subject}}).\n" +
                "Your priority is {{ticket.priority}} in queue {{ticket.queue}}.\n" +
                "Best regards,\n{{agent.firstName}} ({{agent.email}})";

        ContextualPlaceholderEngine.ResolutionResult result = engine.resolve(template, ticket, agent);

        assertNotNull(result);
        assertEquals(0, result.unresolvedTokens().size(), "All placeholders should be resolved");
        assertTrue(result.renderedText().contains("Hello Jane,"));
        assertTrue(result.renderedText().contains("ticket HIRR-TEST-1001 (Unable to access workspace)."));
        assertTrue(result.renderedText().contains("priority is HIGH in queue General Intake."));
        assertTrue(result.renderedText().contains("Best regards,\nJohn (john.smith@hyrrapp.com)"));
    }

    @Test
    @DisplayName("Safely apply defaults when ticket or agent context is null")
    void testSafeDefaultsWhenContextNull() {
        String template = "Hi {{requester.name}}, your ticket {{ticket.reference}} status is {{ticket.status}} by {{agent.name}}.";

        ContextualPlaceholderEngine.ResolutionResult result = engine.resolve(template, null, null);

        assertNotNull(result);
        assertTrue(result.renderedText().contains("Hi Customer,"));
        assertTrue(result.renderedText().contains("ticket this case"));
        assertTrue(result.renderedText().contains("status is OPEN"));
        assertTrue(result.renderedText().contains("by Support Team."));
    }

    @Test
    @DisplayName("Extract first name properly from single word or multi word names")
    void testFirstNameExtraction() {
        TicketDto singleName = TicketDto.builder()
                .publicReference("HIRR-1")
                .requesterName("Alice")
                .build();

        ContextualPlaceholderEngine.ResolutionResult result = engine.resolve("Hi {{requester.firstName}}!", singleName, null);
        assertEquals("Hi Alice!", result.renderedText());

        TicketDto multiName = TicketDto.builder()
                .publicReference("HIRR-2")
                .requesterName("Bob Robert Johnson")
                .build();

        ContextualPlaceholderEngine.ResolutionResult result2 = engine.resolve("Hi {{requester.firstName}}!", multiName, null);
        assertEquals("Hi Bob!", result2.renderedText());
    }

    @Test
    @DisplayName("Reject unallowlisted or dangerous placeholder expressions during validation")
    void testRejectUnallowlistedTokens() {
        String invalidTemplate = "Hello {{requester.name}}, your password is {{user.password}}!";

        BadRequestException ex = assertThrows(BadRequestException.class, () ->
                engine.validateTemplatePlaceholders(invalidTemplate)
        );

        assertTrue(ex.getMessage().contains("user.password"));
        assertTrue(ex.getMessage().contains("Unapproved placeholder"));
    }

    @Test
    @DisplayName("Reject script injection or SpEL evaluation attempts")
    void testRejectSpelInjectionAttempts() {
        String malicious = "Hello {{T(java.lang.Runtime).getRuntime().exec('calc')}}";

        assertThrows(BadRequestException.class, () ->
                engine.validateTemplatePlaceholders(malicious)
        );
    }

    @Test
    @DisplayName("Accept valid template placeholders without exception")
    void testValidateValidTemplate() {
        String validTemplate = "Hi {{requester.firstName}}, ticket {{ticket.reference}} is {{ticket.status}}. - {{agent.firstName}}";
        assertDoesNotThrow(() -> engine.validateTemplatePlaceholders(validTemplate));
    }
}
