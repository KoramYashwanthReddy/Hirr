package com.hyrrapp.modules.resumeintelligence.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.resumeintelligence.dto.ArchitectureDiagnosticDto;
import com.hyrrapp.modules.resumeintelligence.dto.ComponentInventoryItemDto;
import com.hyrrapp.modules.resumeintelligence.dto.IntegrationRiskDto;
import com.hyrrapp.modules.resumeintelligence.dto.ModuleDependencyStatusDto;
import com.hyrrapp.modules.resumeintelligence.dto.ReadinessVerificationResultDto;
import com.hyrrapp.modules.resumeintelligence.dto.ResumeIntelligenceReadinessSummaryDto;
import com.hyrrapp.modules.resumeintelligence.model.ComponentStatus;
import com.hyrrapp.modules.resumeintelligence.model.ModuleImplementationStatus;
import com.hyrrapp.modules.resumeintelligence.model.ModuleReadinessStatus;
import com.hyrrapp.modules.resumeintelligence.model.RiskCategory;
import com.hyrrapp.modules.resumeintelligence.model.RiskSeverity;
import com.hyrrapp.modules.resumeintelligence.service.ResumeIntelligenceReadinessService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ResumeIntelligenceAdminControllerTest {

    private MockMvc mockMvc;

    @Mock
    private ResumeIntelligenceReadinessService readinessService;

    @InjectMocks
    private ResumeIntelligenceAdminController controller;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("Security: Controller class must enforce ADMIN or SUPER_ADMIN role via @PreAuthorize")
    void shouldEnforceAdminPreAuthorizeAnnotation() {
        PreAuthorize preAuth = ResumeIntelligenceAdminController.class.getAnnotation(PreAuthorize.class);
        assertThat(preAuth).isNotNull();
        assertThat(preAuth.value()).isEqualTo("hasAnyRole('ADMIN', 'SUPER_ADMIN')");
    }

    @Test
    @DisplayName("GET /readiness: Should return overall architecture readiness summary")
    void shouldGetReadinessSummary() throws Exception {
        ResumeIntelligenceReadinessSummaryDto summary = ResumeIntelligenceReadinessSummaryDto.builder()
                .overallStatus("ACTION_REQUIRED")
                .totalModules(25)
                .completedModules(1)
                .readyModules(1)
                .blockedModules(23)
                .verifiedExistingCount(5)
                .missingCount(3)
                .totalRisks(6)
                .criticalRisks(1)
                .lastVerificationTimestamp(LocalDateTime.now())
                .deterministicEngineConstrained(true)
                .build();

        when(readinessService.getReadinessSummary()).thenReturn(summary);

        mockMvc.perform(get("/api/v1/admin/resume-intelligence/readiness")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.overallStatus").value("ACTION_REQUIRED"))
                .andExpect(jsonPath("$.data.totalModules").value(25))
                .andExpect(jsonPath("$.data.completedModules").value(1))
                .andExpect(jsonPath("$.data.deterministicEngineConstrained").value(true));

        verify(readinessService).getReadinessSummary();
    }

    @Test
    @DisplayName("GET /components: Should return verified component inventory")
    void shouldGetComponentInventory() throws Exception {
        ComponentInventoryItemDto item = ComponentInventoryItemDto.builder()
                .id("CAP-01")
                .componentName("CandidateResumeServiceImpl")
                .status(ComponentStatus.VERIFIED_EXISTING)
                .filePath("src/main/java/com/hyrrapp/modules/candidate/service/impl/CandidateResumeServiceImpl.java")
                .responsibility("Multipart upload and magic-byte validation")
                .build();

        when(readinessService.getComponentInventory()).thenReturn(List.of(item));

        mockMvc.perform(get("/api/v1/admin/resume-intelligence/components")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].id").value("CAP-01"))
                .andExpect(jsonPath("$.data[0].componentName").value("CandidateResumeServiceImpl"))
                .andExpect(jsonPath("$.data[0].status").value("VERIFIED_EXISTING"));

        verify(readinessService).getComponentInventory();
    }

    @Test
    @DisplayName("GET /modules: Should return 25-module dependency roadmap")
    void shouldGetModuleDependencyStatus() throws Exception {
        ModuleDependencyStatusDto m01 = ModuleDependencyStatusDto.builder()
                .moduleNumber(1)
                .moduleName("Resume Intelligence Architecture & Existing-System Integration")
                .phase(1)
                .phaseName("Phase 1 — Document Processing Foundation")
                .implementationStatus(ModuleImplementationStatus.COMPLETED)
                .readinessStatus(ModuleReadinessStatus.READY)
                .dependencies(Collections.emptyList())
                .build();

        when(readinessService.getModuleDependencyStatus()).thenReturn(List.of(m01));

        mockMvc.perform(get("/api/v1/admin/resume-intelligence/modules")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].moduleNumber").value(1))
                .andExpect(jsonPath("$.data[0].implementationStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.data[0].readinessStatus").value("READY"));

        verify(readinessService).getModuleDependencyStatus();
    }

    @Test
    @DisplayName("GET /risks: Should return prioritized integration risks")
    void shouldGetIntegrationRisks() throws Exception {
        IntegrationRiskDto risk = IntegrationRiskDto.builder()
                .riskId("RSK-01")
                .title("Complete Absence of Document Text Extraction Dependencies")
                .category(RiskCategory.DEPENDENCY)
                .severity(RiskSeverity.CRITICAL)
                .affectedModules(List.of(3, 4, 5, 6))
                .mitigationStrategy("Add Apache Tika in Module 03")
                .status("VERIFIED_GAP")
                .build();

        when(readinessService.getIntegrationRisks()).thenReturn(List.of(risk));

        mockMvc.perform(get("/api/v1/admin/resume-intelligence/risks")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].riskId").value("RSK-01"))
                .andExpect(jsonPath("$.data[0].severity").value("CRITICAL"));

        verify(readinessService).getIntegrationRisks();
    }

    @Test
    @DisplayName("GET /diagnostics: Should return safe system diagnostics")
    void shouldGetDiagnostics() throws Exception {
        ArchitectureDiagnosticDto diagnostics = ArchitectureDiagnosticDto.builder()
                .jvmVersion("21.0.12")
                .jvmHeapUsedMb(256)
                .databaseConnected(true)
                .databasePingMs(4)
                .canonicalSkillsLoaded(53)
                .outboxServiceActive(true)
                .tikaLibrariesPresent(false)
                .securityPosture("Stateless JWT + RBAC")
                .build();

        when(readinessService.getDiagnostics()).thenReturn(diagnostics);

        mockMvc.perform(get("/api/v1/admin/resume-intelligence/diagnostics")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.jvmVersion").value("21.0.12"))
                .andExpect(jsonPath("$.data.databaseConnected").value(true))
                .andExpect(jsonPath("$.data.canonicalSkillsLoaded").value(53));

        verify(readinessService).getDiagnostics();
    }

    @Test
    @DisplayName("POST /verify: Should trigger on-demand readiness verification sweep")
    void shouldVerifyReadiness() throws Exception {
        ReadinessVerificationResultDto result = ReadinessVerificationResultDto.builder()
                .verificationId("VERIF-TEST1234")
                .timestamp(LocalDateTime.now())
                .summary(ResumeIntelligenceReadinessSummaryDto.builder()
                        .overallStatus("ACTION_REQUIRED")
                        .totalModules(25)
                        .completedModules(1)
                        .build())
                .components(Collections.emptyList())
                .modules(Collections.emptyList())
                .risks(Collections.emptyList())
                .build();

        when(readinessService.verifyArchitectureReadiness()).thenReturn(result);

        mockMvc.perform(post("/api/v1/admin/resume-intelligence/verify")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.verificationId").value("VERIF-TEST1234"));

        verify(readinessService).verifyArchitectureReadiness();
    }
}

