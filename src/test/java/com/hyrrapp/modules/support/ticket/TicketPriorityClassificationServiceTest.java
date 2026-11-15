package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.ticket.priority.dto.*;
import com.hyrrapp.modules.support.ticket.priority.service.impl.TicketPriorityClassificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TicketPriorityClassificationServiceTest {

    private TicketPriorityClassificationServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new TicketPriorityClassificationServiceImpl();
        service.init();
    }

    @Test
    @DisplayName("Priorities must exist with deterministic ordering where lower rank means higher priority")
    void testPriorityOrderingAndRanks() {
        List<PriorityDefinitionDto> priorities = service.getPriorities();
        assertNotNull(priorities);
        assertEquals(5, priorities.size());

        assertEquals("CRITICAL", priorities.get(0).getCode());
        assertEquals(1, priorities.get(0).getRankOrder());

        assertEquals("URGENT", priorities.get(1).getCode());
        assertEquals(2, priorities.get(1).getRankOrder());

        assertEquals("HIGH", priorities.get(2).getCode());
        assertEquals(3, priorities.get(2).getRankOrder());

        assertEquals("NORMAL", priorities.get(3).getCode());
        assertEquals(4, priorities.get(3).getRankOrder());

        assertEquals("LOW", priorities.get(4).getCode());
        assertEquals(5, priorities.get(4).getRankOrder());
    }

    @Test
    @DisplayName("Severities must be orthogonal to priority with distinct defect classifications")
    void testSeverityIndependence() {
        List<SeverityDefinitionDto> severities = service.getSeverities();
        assertNotNull(severities);
        assertEquals(4, severities.size());

        assertEquals("SEV_1", severities.get(0).getCode());
        assertEquals(1, severities.get(0).getRankOrder());

        assertEquals("SEV_2", severities.get(1).getCode());
        assertEquals(2, severities.get(1).getRankOrder());

        assertEquals("SEV_3", severities.get(2).getCode());
        assertEquals(3, severities.get(2).getRankOrder());

        assertEquals("SEV_4", severities.get(3).getCode());
        assertEquals(4, severities.get(3).getRankOrder());
    }

    @Test
    @DisplayName("Urgencies represent temporal need for action")
    void testUrgencyDimensions() {
        List<UrgencyDefinitionDto> urgencies = service.getUrgencies();
        assertNotNull(urgencies);
        assertEquals(4, urgencies.size());

        assertTrue(urgencies.stream().anyMatch(u -> "CRITICAL".equals(u.getCode())));
        assertTrue(urgencies.stream().anyMatch(u -> "HIGH".equals(u.getCode())));
        assertTrue(urgencies.stream().anyMatch(u -> "MEDIUM".equals(u.getCode())));
        assertTrue(urgencies.stream().anyMatch(u -> "LOW".equals(u.getCode())));
    }

    @Test
    @DisplayName("Customer impacts distinguish scope and restrict systemic platform claims")
    void testImpactScopesAndCustomerSelectability() {
        List<ImpactDefinitionDto> impacts = service.getImpacts();
        assertNotNull(impacts);
        assertEquals(5, impacts.size());

        ImpactDefinitionDto platform = service.getImpactByCode("PLATFORM_WIDE").orElseThrow();
        assertTrue(platform.isRequiresAdminOverride());
        assertFalse(platform.isCustomerSelectable());

        ImpactDefinitionDto multiComp = service.getImpactByCode("MULTIPLE_COMPANIES").orElseThrow();
        assertTrue(multiComp.isRequiresAdminOverride());
        assertFalse(multiComp.isCustomerSelectable());

        ImpactDefinitionDto singleComp = service.getImpactByCode("SINGLE_COMPANY").orElseThrow();
        assertFalse(singleComp.isRequiresAdminOverride());
        assertTrue(singleComp.isCustomerSelectable());

        ImpactDefinitionDto individual = service.getImpactByCode("INDIVIDUAL_USER").orElseThrow();
        assertFalse(individual.isRequiresAdminOverride());
        assertTrue(individual.isCustomerSelectable());
    }

    @Test
    @DisplayName("Deterministic priority recommendation matrix evaluates valid combinations")
    void testDeterministicPriorityRecommendationMatrix() {
        // SEV_1 Catastrophic
        assertEquals("CRITICAL", service.recommendPriority("SEV_1", "CRITICAL", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("CRITICAL", service.recommendPriority("SEV_1", "HIGH", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("URGENT", service.recommendPriority("SEV_1", "MEDIUM", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("URGENT", service.recommendPriority("SEV_1", "LOW", "INDIVIDUAL_USER").getRecommendedPriority());

        // SEV_2 Major
        assertEquals("CRITICAL", service.recommendPriority("SEV_2", "CRITICAL", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("URGENT", service.recommendPriority("SEV_2", "HIGH", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("HIGH", service.recommendPriority("SEV_2", "MEDIUM", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("HIGH", service.recommendPriority("SEV_2", "LOW", "INDIVIDUAL_USER").getRecommendedPriority());

        // SEV_3 Moderate
        assertEquals("HIGH", service.recommendPriority("SEV_3", "CRITICAL", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("NORMAL", service.recommendPriority("SEV_3", "HIGH", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("NORMAL", service.recommendPriority("SEV_3", "MEDIUM", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("LOW", service.recommendPriority("SEV_3", "LOW", "INDIVIDUAL_USER").getRecommendedPriority());

        // SEV_4 Minor
        assertEquals("NORMAL", service.recommendPriority("SEV_4", "CRITICAL", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("LOW", service.recommendPriority("SEV_4", "HIGH", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("LOW", service.recommendPriority("SEV_4", "MEDIUM", "INDIVIDUAL_USER").getRecommendedPriority());
        assertEquals("LOW", service.recommendPriority("SEV_4", "LOW", "INDIVIDUAL_USER").getRecommendedPriority());
    }

    @Test
    @DisplayName("PLATFORM_WIDE systemic impact escalates recommendation to CRITICAL")
    void testPlatformWideImpactEscalation() {
        PriorityRecommendationResultDto result = service.recommendPriority("SEV_4", "LOW", "PLATFORM_WIDE");
        assertEquals("CRITICAL", result.getRecommendedPriority());
        assertTrue(result.getExplanation().contains("PLATFORM_WIDE"));
    }

    @Test
    @DisplayName("MULTIPLE_COMPANIES impact escalates low/normal recommendation to URGENT")
    void testMultipleCompaniesImpactEscalation() {
        PriorityRecommendationResultDto result = service.recommendPriority("SEV_3", "MEDIUM", "MULTIPLE_COMPANIES");
        assertEquals("URGENT", result.getRecommendedPriority());
        assertTrue(result.getExplanation().contains("MULTIPLE_COMPANIES"));
    }

    @Test
    @DisplayName("Customer cannot forge authoritative CRITICAL or URGENT operational priority")
    void testValidateClassificationValues_RejectsCustomerCriticalPriority() {
        assertThrows(BadRequestException.class, () ->
                service.validateClassificationValues("CRITICAL", null, "MEDIUM", "INDIVIDUAL_USER", false));

        assertThrows(BadRequestException.class, () ->
                service.validateClassificationValues("URGENT", null, "MEDIUM", "INDIVIDUAL_USER", false));

        // NORMAL or LOW is valid for customers
        assertDoesNotThrow(() ->
                service.validateClassificationValues("NORMAL", null, "MEDIUM", "INDIVIDUAL_USER", false));
    }

    @Test
    @DisplayName("Customer cannot specify authoritative defect severity")
    void testValidateClassificationValues_RejectsCustomerAuthoritativeSeverity() {
        assertThrows(BadRequestException.class, () ->
                service.validateClassificationValues("NORMAL", "SEV_1", "MEDIUM", "INDIVIDUAL_USER", false));
    }

    @Test
    @DisplayName("Customer cannot specify PLATFORM_WIDE impact without agent authority")
    void testValidateClassificationValues_RejectsCustomerPlatformWideImpact() {
        assertThrows(BadRequestException.class, () ->
                service.validateClassificationValues("NORMAL", null, "MEDIUM", "PLATFORM_WIDE", false));
    }

    @Test
    @DisplayName("Customer reporting SINGLE_COMPANY impact requires verified companyId")
    void testValidateCustomerReportedValues_RejectsEntireCompanyWithoutCompanyId() {
        assertThrows(BadRequestException.class, () ->
                service.validateCustomerReportedValues("HIGH", "SINGLE_COMPANY", null));

        assertThrows(BadRequestException.class, () ->
                service.validateCustomerReportedValues("HIGH", "SINGLE_COMPANY", "   "));

        assertDoesNotThrow(() ->
                service.validateCustomerReportedValues("HIGH", "SINGLE_COMPANY", "COMP-ACME-CORP"));
    }

    @Test
    @DisplayName("Inactive priority level cannot be newly assigned")
    void testInactivePriorityRejection() {
        service.toggleActiveStatus("PRIORITY", "LOW", false);

        assertThrows(BadRequestException.class, () ->
                service.validateClassificationValues("LOW", "SEV_3", "MEDIUM", "INDIVIDUAL_USER", true));
    }

    @Test
    @DisplayName("Admin can create new priority definition and toggle its status")
    void testCreateAndTogglePriority() {
        CreateClassificationDefinitionRequest req = CreateClassificationDefinitionRequest.builder()
                .dimension("PRIORITY")
                .code("EMERGENCY")
                .name("Emergency Priority")
                .description("Off-hours critical emergency")
                .rankOrder(0)
                .active(true)
                .displayColor("#b91c1c")
                .build();

        PriorityDefinitionDto created = service.createPriority(req);
        assertEquals("EMERGENCY", created.getCode());
        assertTrue(created.isActive());

        service.toggleActiveStatus("PRIORITY", "EMERGENCY", false);
        assertFalse(service.getPriorityByCode("EMERGENCY").orElseThrow().isActive());
    }

    @Test
    @DisplayName("Options endpoint hides internal severity and platform impact from customers")
    void testClassificationOptionsRoleFiltering() {
        ClassificationOptionsDto customerOptions = service.getOptions(false);
        assertEquals(0, customerOptions.getSeverities().size());
        assertTrue(customerOptions.getPriorities().stream().allMatch(p -> p.getRankOrder() >= 4));
        assertTrue(customerOptions.getImpacts().stream().allMatch(ImpactDefinitionDto::isCustomerSelectable));

        ClassificationOptionsDto agentOptions = service.getOptions(true);
        assertEquals(4, agentOptions.getSeverities().size());
        assertEquals(5, agentOptions.getPriorities().size());
        assertEquals(5, agentOptions.getImpacts().size());
    }
}

