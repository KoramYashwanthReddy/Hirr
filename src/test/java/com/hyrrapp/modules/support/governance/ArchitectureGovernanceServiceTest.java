package com.hyrrapp.modules.support.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.governance.dto.ArchitectureDecisionRecordDto;
import com.hyrrapp.modules.support.governance.dto.ArchitectureGovernanceSummaryDto;
import com.hyrrapp.modules.support.governance.dto.GovernanceValidationReportDto;
import com.hyrrapp.modules.support.governance.dto.NonFunctionalRequirementDto;
import com.hyrrapp.modules.support.governance.service.impl.ArchitectureGovernanceServiceImpl;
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
class ArchitectureGovernanceServiceTest {

    @Mock
    private ResourceLoader resourceLoader;

    private ObjectMapper objectMapper;

    @InjectMocks
    private ArchitectureGovernanceServiceImpl service;

    private final String sampleGovernanceJson = """
            {
              "system": "HirrApp Enterprise Support Platform",
              "phase": 1,
              "module": 5,
              "roadmapTotalModules": 120,
              "roadmapTotalPhases": 24,
              "version": "1.0.0",
              "adrs": [
                {
                  "adrId": "ADR-0001",
                  "title": "Modular Monolith",
                  "status": "ACCEPTED",
                  "owner": "Architect",
                  "category": "Architecture",
                  "problemStatement": "Premature microservices",
                  "decisionRationale": "Keep in-process",
                  "alternativesConsidered": ["Full microservices"],
                  "consequences": "Low complexity",
                  "relatedRoadmapModules": [1, 2, 3]
                }
              ],
              "nfrs": [
                {
                  "nfrId": "SUP-NFR-0001",
                  "title": "Response time",
                  "qualityAttribute": "Performance",
                  "priority": "P1",
                  "approvalStatus": "APPROVED",
                  "targetThreshold": "p95 < 250ms",
                  "measurementMethod": "k6 load test",
                  "verificationStrategy": "Load test",
                  "verificationStatus": "VERIFIED_TEST_BASELINE",
                  "relatedRoadmapModules": [21]
                }
              ],
              "moduleAcceptanceCriteria": [
                {
                  "moduleNumber": 1,
                  "moduleName": "Complete Support System Repository Audit & Existing Functionality Assessment",
                  "scope": "Repository audit",
                  "prerequisites": "HirrApp Core",
                  "acceptanceStatus": "PASS",
                  "releaseBlockingCriteria": "Fabricated results",
                  "verificationEvidence": "Tests passed"
                }
              ]
            }
            """;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        service = new ArchitectureGovernanceServiceImpl(resourceLoader, objectMapper);
        Resource mockRes = new ByteArrayResource(sampleGovernanceJson.getBytes(StandardCharsets.UTF_8));
        when(resourceLoader.getResource(anyString())).thenReturn(mockRes);
        service.init();
    }

    @Test
    @DisplayName("getGovernanceSummary returns parsed registry summary")
    void testGetGovernanceSummary() {
        ArchitectureGovernanceSummaryDto summary = service.getGovernanceSummary();

        assertThat(summary).isNotNull();
        assertThat(summary.getSystem()).isEqualTo("HirrApp Enterprise Support Platform");
        assertThat(summary.getModule()).isEqualTo(5);
        assertThat(summary.getTotalAdrs()).isEqualTo(1);
        assertThat(summary.getAcceptedAdrs()).isEqualTo(1);
        assertThat(summary.getTotalNfrs()).isEqualTo(1);
        assertThat(summary.getVerifiedNfrs()).isEqualTo(1);
    }

    @Test
    @DisplayName("listAdrs filters by status and category")
    void testListAdrs() {
        List<ArchitectureDecisionRecordDto> adrs = service.listAdrs("ACCEPTED", null);
        assertThat(adrs).hasSize(1);
        assertThat(adrs.get(0).getAdrId()).isEqualTo("ADR-0001");

        List<ArchitectureDecisionRecordDto> empty = service.listAdrs("REJECTED", null);
        assertThat(empty).isEmpty();
    }

    @Test
    @DisplayName("getAdrById returns ADR or throws exception")
    void testGetAdrById() {
        ArchitectureDecisionRecordDto adr = service.getAdrById("ADR-0001");
        assertThat(adr.getTitle()).isEqualTo("Modular Monolith");

        assertThatThrownBy(() -> service.getAdrById("UNKNOWN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ADR not found");
    }

    @Test
    @DisplayName("listNfrs filters by qualityAttribute, priority, and status")
    void testListNfrs() {
        List<NonFunctionalRequirementDto> nfrs = service.listNfrs("Performance", "P1", "APPROVED");
        assertThat(nfrs).hasSize(1);
        assertThat(nfrs.get(0).getNfrId()).isEqualTo("SUP-NFR-0001");
    }

    @Test
    @DisplayName("validateGovernance returns valid status for consistent registry")
    void testValidateGovernance() {
        GovernanceValidationReportDto report = service.validateGovernance();
        assertThat(report.isValid()).isTrue();
        assertThat(report.getErrors()).isEmpty();
    }
}

