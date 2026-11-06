package com.hyrrapp.modules.resumeintelligence.enrichment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.service.CandidateProfileEnrichmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 16: Profile Auto-Enrichment REST Controller Unit Tests")
class CandidateProfileEnrichmentControllerTest {

    @Mock
    private CandidateProfileEnrichmentService enrichmentService;

    private CandidateProfileEnrichmentController controller;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        controller = new CandidateProfileEnrichmentController(enrichmentService);

        User user = User.builder()
                .id(101L)
                .email("alex@example.com")
                .firstName("Alex")
                .lastName("Smith")
                .role(Role.USER)
                .build();
        principal = UserPrincipal.create(user);
    }

    @Test
    @DisplayName("POST /trigger: Successfully executes profile enrichment")
    void testTriggerEnrichment() {
        TriggerEnrichmentRequest request = TriggerEnrichmentRequest.builder().stagingId(202L).build();
        ProfileEnrichmentOperationDto dto = ProfileEnrichmentOperationDto.builder()
                .id(1L)
                .enrichmentKey("ENR-TEST01")
                .status(EnrichmentOperationStatus.COMPLETED)
                .fieldsExaminedCount(8)
                .fieldsAddedCount(3)
                .build();

        when(enrichmentService.triggerEnrichment(eq(principal), any(TriggerEnrichmentRequest.class))).thenReturn(dto);

        ResponseEntity<ApiResponse<ProfileEnrichmentOperationDto>> response = controller.triggerEnrichment(principal, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getData().getEnrichmentKey()).isEqualTo("ENR-TEST01");
        assertThat(response.getBody().getData().getStatus()).isEqualTo(EnrichmentOperationStatus.COMPLETED);
    }

    @Test
    @DisplayName("GET /latest: Retrieves latest profile enrichment operation")
    void testGetLatestEnrichment() {
        ProfileEnrichmentOperationDto dto = ProfileEnrichmentOperationDto.builder()
                .id(5L)
                .status(EnrichmentOperationStatus.COMPLETED)
                .build();

        when(enrichmentService.getLatestEnrichment(principal)).thenReturn(dto);

        ResponseEntity<ApiResponse<ProfileEnrichmentOperationDto>> response = controller.getLatestEnrichment(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("GET /{enrichmentId}: Retrieves specific enrichment operation")
    void testGetEnrichmentById() {
        ProfileEnrichmentOperationDto dto = ProfileEnrichmentOperationDto.builder()
                .id(12L)
                .enrichmentKey("ENR-12")
                .build();

        when(enrichmentService.getEnrichmentById(principal, 12L)).thenReturn(dto);

        ResponseEntity<ApiResponse<ProfileEnrichmentOperationDto>> response = controller.getEnrichmentById(principal, 12L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getEnrichmentKey()).isEqualTo("ENR-12");
    }

    @Test
    @DisplayName("GET /history: Retrieves list of candidate enrichment operations")
    void testListEnrichmentHistory() {
        ProfileEnrichmentOperationDto op1 = ProfileEnrichmentOperationDto.builder().id(1L).build();
        ProfileEnrichmentOperationDto op2 = ProfileEnrichmentOperationDto.builder().id(2L).build();

        when(enrichmentService.listEnrichmentHistory(principal)).thenReturn(List.of(op1, op2));

        ResponseEntity<ApiResponse<List<ProfileEnrichmentOperationDto>>> response = controller.listEnrichmentHistory(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(2);
    }

    @Test
    @DisplayName("GET /{enrichmentId}/changes: Retrieves field changes")
    void testGetFieldChanges() {
        ProfileEnrichmentFieldChangeDto fc = ProfileEnrichmentFieldChangeDto.builder()
                .id(10L)
                .sectionName("Skills")
                .fieldIdentifier("skill:Java")
                .changeType(EnrichmentChangeType.RECORD_ADDED)
                .build();

        when(enrichmentService.getFieldChanges(principal, 1L)).thenReturn(List.of(fc));

        ResponseEntity<ApiResponse<List<ProfileEnrichmentFieldChangeDto>>> response = controller.getFieldChanges(principal, 1L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
        assertThat(response.getBody().getData().get(0).getFieldIdentifier()).isEqualTo("skill:Java");
    }

    @Test
    @DisplayName("GET /conflicts: Retrieves unresolved conflicts")
    void testGetUnresolvedConflicts() {
        ProfileEnrichmentConflictDto conflict = ProfileEnrichmentConflictDto.builder()
                .id(21L)
                .sectionName("Personal Info")
                .fieldIdentifier("headline")
                .status(EnrichmentConflictStatus.UNRESOLVED)
                .build();

        when(enrichmentService.getUnresolvedConflicts(principal)).thenReturn(List.of(conflict));

        ResponseEntity<ApiResponse<List<ProfileEnrichmentConflictDto>>> response = controller.getUnresolvedConflicts(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("POST /conflicts/{conflictId}/resolve: Successfully resolves conflict")
    void testResolveConflict() {
        ResolveConflictRequest req = ResolveConflictRequest.builder()
                .action(ConflictResolutionAction.ACCEPT_PROPOSED)
                .notes("Accept updated headline")
                .build();

        ProfileEnrichmentConflictDto resolved = ProfileEnrichmentConflictDto.builder()
                .id(21L)
                .status(EnrichmentConflictStatus.RESOLVED_ACCEPT_PROPOSED)
                .resolutionStrategy("ACCEPT_PROPOSED")
                .build();

        when(enrichmentService.resolveConflict(eq(principal), eq(21L), any(ResolveConflictRequest.class))).thenReturn(resolved);

        ResponseEntity<ApiResponse<ProfileEnrichmentConflictDto>> response = controller.resolveConflict(principal, 21L, req);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getStatus()).isEqualTo(EnrichmentConflictStatus.RESOLVED_ACCEPT_PROPOSED);
    }

    @Test
    @DisplayName("GET /summary: Retrieves enrichment summary metrics")
    void testGetSummary() {
        ProfileEnrichmentSummaryDto summary = ProfileEnrichmentSummaryDto.builder()
                .totalEnrichmentsCount(4)
                .totalFieldsAdded(12)
                .unresolvedConflictsCount(1)
                .build();

        when(enrichmentService.getEnrichmentSummary(principal)).thenReturn(summary);

        ResponseEntity<ApiResponse<ProfileEnrichmentSummaryDto>> response = controller.getEnrichmentSummary(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().getData().getTotalEnrichmentsCount()).isEqualTo(4);
        assertThat(response.getBody().getData().getTotalFieldsAdded()).isEqualTo(12);
    }
}

