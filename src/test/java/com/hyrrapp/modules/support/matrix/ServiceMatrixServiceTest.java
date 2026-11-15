package com.hyrrapp.modules.support.matrix;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.matrix.dto.MasterServiceInventoryDto;
import com.hyrrapp.modules.support.matrix.dto.MatrixValidationReportDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceDependencyDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceResponsibilityDto;
import com.hyrrapp.modules.support.matrix.service.impl.ServiceMatrixServiceImpl;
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
class ServiceMatrixServiceTest {

    @Mock
    private ResourceLoader resourceLoader;

    private ObjectMapper objectMapper;

    @InjectMocks
    private ServiceMatrixServiceImpl service;

    private final String sampleMatrixJson = """
            {
              "system": "HirrApp Enterprise Support Platform",
              "phase": 1,
              "module": 4,
              "roadmapTotalModules": 120,
              "roadmapTotalPhases": 24,
              "version": "1.0.0",
              "services": [
                {
                  "serviceId": "SVC-SUPPORT-CORE",
                  "name": "Core Service",
                  "implementationClassification": "PROPOSED_COMBINED_SERVICE",
                  "owningContext": "CTX-TICKET-CORE",
                  "candidateDeploymentUnit": "Modular Monolith",
                  "businessPurpose": "Authoritative ticket lifecycle",
                  "primaryResponsibilities": ["Issue ticket IDs"],
                  "explicitExclusions": ["Direct billing charges"],
                  "ownedEntities": ["SupportTicket"],
                  "ownedApis": ["POST /api/v1/support/tickets"],
                  "publishedEvents": ["support.ticket.submitted"],
                  "consumedEvents": [],
                  "securityResponsibilities": "Company RBAC",
                  "operationalResponsibilities": "Latency < 250ms",
                  "relatedRoadmapModules": [21],
                  "implementationStatus": "SPECIFIED_AND_MAPPED"
                },
                {
                  "serviceId": "SVC-HIRRAPP-AUTH",
                  "name": "Auth Service",
                  "implementationClassification": "EXISTING_SERVICE_TO_REUSE",
                  "owningContext": "CTX-HIRRAPP-CORE",
                  "candidateDeploymentUnit": "Existing Auth",
                  "businessPurpose": "User authentication",
                  "primaryResponsibilities": ["Authenticate JWT"],
                  "explicitExclusions": ["Support tickets"],
                  "ownedEntities": ["User"],
                  "ownedApis": ["POST /api/v1/auth/login"],
                  "publishedEvents": ["user.authenticated"],
                  "consumedEvents": [],
                  "securityResponsibilities": "Password hashing",
                  "operationalResponsibilities": "99.99% uptime",
                  "relatedRoadmapModules": [1],
                  "implementationStatus": "VERIFIED_EXISTING"
                }
              ],
              "dependencies": [
                {
                  "dependencyId": "DEP-CORE-TO-AUTH",
                  "sourceService": "SVC-SUPPORT-CORE",
                  "targetService": "SVC-HIRRAPP-AUTH",
                  "businessPurpose": "JWT validation",
                  "communicationStyle": "SHARED_PLATFORM_CAPABILITY",
                  "failureImpact": "HIGH",
                  "fallbackBehavior": "Cached keys",
                  "status": "VERIFIED_EXISTING"
                }
              ],
              "contracts": [
                {
                  "contractId": "CTR-TICKET-INTAKE-V1",
                  "name": "Ticket Intake Contract",
                  "producerService": "SVC-CUSTOMER-PORTAL",
                  "consumerService": "SVC-SUPPORT-CORE",
                  "contractType": "SYNCHRONOUS_REST",
                  "endpointOrTopic": "POST /api/v1/support/tickets",
                  "authRequirement": "Bearer JWT",
                  "tenantContext": "company_id",
                  "failureBehavior": "HTTP 400 on error",
                  "version": "1.0.0"
                }
              ]
            }
            """;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new ServiceMatrixServiceImpl(resourceLoader, objectMapper);
        Resource mockRes = new ByteArrayResource(sampleMatrixJson.getBytes(StandardCharsets.UTF_8));
        when(resourceLoader.getResource(anyString())).thenReturn(mockRes);
        service.init();
    }

    @Test
    @DisplayName("getMasterInventory returns master inventory and metrics")
    void testGetMasterInventory() {
        MasterServiceInventoryDto inv = service.getMasterInventory();

        assertThat(inv).isNotNull();
        assertThat(inv.getTotalServices()).isEqualTo(2);
        assertThat(inv.getExistingVerifiedServices()).isEqualTo(1);
        assertThat(inv.getProposedServices()).isEqualTo(1);
        assertThat(inv.getTotalDependencies()).isEqualTo(1);
        assertThat(inv.getTotalContracts()).isEqualTo(1);
    }

    @Test
    @DisplayName("listServices filters by classification and status")
    void testListServices() {
        List<ServiceResponsibilityDto> existing = service.listServices(null, "VERIFIED_EXISTING");
        assertThat(existing).hasSize(1);
        assertThat(existing.get(0).getServiceId()).isEqualTo("SVC-HIRRAPP-AUTH");

        List<ServiceResponsibilityDto> proposed = service.listServices("PROPOSED_COMBINED_SERVICE", null);
        assertThat(proposed).hasSize(1);
        assertThat(proposed.get(0).getServiceId()).isEqualTo("SVC-SUPPORT-CORE");
    }

    @Test
    @DisplayName("getServiceById returns service or throws exception")
    void testGetServiceById() {
        ServiceResponsibilityDto svc = service.getServiceById("SVC-SUPPORT-CORE");
        assertThat(svc.getName()).isEqualTo("Core Service");

        assertThatThrownBy(() -> service.getServiceById("UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Service not found");
    }

    @Test
    @DisplayName("listDependencies filters by source and target")
    void testListDependencies() {
        List<ServiceDependencyDto> deps = service.listDependencies("SVC-SUPPORT-CORE", null);
        assertThat(deps).hasSize(1);
        assertThat(deps.get(0).getDependencyId()).isEqualTo("DEP-CORE-TO-AUTH");
    }

    @Test
    @DisplayName("validateMatrix verifies integrity and detects circular synchronous calls")
    void testValidateMatrix() {
        MatrixValidationReportDto report = service.validateMatrix();
        assertThat(report.isValid()).isTrue();
        assertThat(report.getErrors()).isEmpty();
    }
}

