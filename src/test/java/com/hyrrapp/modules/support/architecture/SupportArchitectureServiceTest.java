package com.hyrrapp.modules.support.architecture;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.architecture.dto.ArchitectureValidationReportDto;
import com.hyrrapp.modules.support.architecture.dto.BoundedContextDto;
import com.hyrrapp.modules.support.architecture.dto.CandidateServiceDto;
import com.hyrrapp.modules.support.architecture.dto.SupportArchitectureOverviewDto;
import com.hyrrapp.modules.support.architecture.service.impl.SupportArchitectureServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupportArchitectureServiceTest {

    @Mock
    private ResourceLoader resourceLoader;

    private ObjectMapper objectMapper;

    @InjectMocks
    private SupportArchitectureServiceImpl service;

    private final String sampleJson = """
            {
              "system": "HirrApp Enterprise Support Platform",
              "phase": 1,
              "module": 3,
              "roadmapTotalModules": 120,
              "roadmapTotalPhases": 24,
              "version": "1.0.0",
              "boundedContexts": [
                {
                  "contextId": "CTX-TICKET-CORE",
                  "name": "Support Ticket & Case Management",
                  "businessPurpose": "Authoritative lifecycle management",
                  "responsibilities": ["Issue unique IDs"],
                  "explicitExclusions": ["Direct UI"],
                  "candidateServiceBoundary": "SVC-SUPPORT-CORE",
                  "serviceClassification": "PROPOSED_COMBINED_SERVICE",
                  "ownedData": ["support_tickets"],
                  "referencedExternalData": ["hyrr_users.id"],
                  "upstreamContexts": [],
                  "downstreamContexts": [],
                  "relevantRoadmapModules": [21, 22]
                }
              ],
              "candidateServices": [
                {
                  "serviceId": "SVC-SUPPORT-CORE",
                  "name": "Core Service",
                  "classification": "PROPOSED_COMBINED_SERVICE",
                  "rationale": "High cohesion",
                  "includedContexts": ["CTX-TICKET-CORE"],
                  "scalingStrategy": "Horizontal",
                  "storageIsolation": "PostgreSQL",
                  "operationalRisk": "Medium"
                }
              ],
              "domainEvents": [
                {
                  "eventId": "EVT-TICKET-SUBMITTED-V1",
                  "name": "support.ticket.submitted",
                  "producerContext": "CTX-TICKET-CORE",
                  "consumerContexts": [],
                  "businessMeaning": "Ticket created",
                  "version": 1,
                  "payloadSummary": "ticketId",
                  "sensitivity": "LOW"
                }
              ],
              "dataOwnership": [
                {
                  "entity": "SupportTicket",
                  "owningContext": "CTX-TICKET-CORE",
                  "authoritativeSystem": "HirrApp PostgreSQL",
                  "tenantScope": "COMPANY_OR_USER",
                  "sensitivity": "RESTRICTED"
                }
              ]
            }
            """;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new SupportArchitectureServiceImpl(resourceLoader, objectMapper);
        Resource mockRes = new ByteArrayResource(sampleJson.getBytes(StandardCharsets.UTF_8));
        when(resourceLoader.getResource(anyString())).thenReturn(mockRes);
        service.init();
    }

    @Test
    @DisplayName("getArchitectureOverview returns parsed JSON catalog")
    void testGetArchitectureOverview() {
        SupportArchitectureOverviewDto overview = service.getArchitectureOverview();

        assertThat(overview).isNotNull();
        assertThat(overview.getSystem()).isEqualTo("HirrApp Enterprise Support Platform");
        assertThat(overview.getModule()).isEqualTo(3);
        assertThat(overview.getRoadmapTotalModules()).isEqualTo(120);
        assertThat(overview.getTotalBoundedContexts()).isEqualTo(1);
        assertThat(overview.getTotalCandidateServices()).isEqualTo(1);
        assertThat(overview.getTotalDomainEvents()).isEqualTo(1);
        assertThat(overview.getTotalDataOwnershipItems()).isEqualTo(1);
    }

    @Test
    @DisplayName("listBoundedContexts returns list of contexts")
    void testListBoundedContexts() {
        List<BoundedContextDto> list = service.listBoundedContexts();

        assertThat(list).hasSize(1);
        assertThat(list.get(0).getContextId()).isEqualTo("CTX-TICKET-CORE");
    }

    @Test
    @DisplayName("getBoundedContextById returns context when found")
    void testGetBoundedContextByIdFound() {
        BoundedContextDto ctx = service.getBoundedContextById("CTX-TICKET-CORE");

        assertThat(ctx.getName()).isEqualTo("Support Ticket & Case Management");
    }

    @Test
    @DisplayName("getBoundedContextById throws exception when not found")
    void testGetBoundedContextByIdNotFound() {
        assertThatThrownBy(() -> service.getBoundedContextById("UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Bounded context not found");
    }

    @Test
    @DisplayName("validateArchitecture returns valid status for consistent catalog")
    void testValidateArchitecture() {
        ArchitectureValidationReportDto report = service.validateArchitecture();

        assertThat(report.isValid()).isTrue();
        assertThat(report.getErrors()).isEmpty();
        assertThat(report.getTotalContextsChecked()).isEqualTo(1);
        assertThat(report.getTotalServicesChecked()).isEqualTo(1);
    }
}

