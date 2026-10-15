package com.hyrrapp.modules.company;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkItemResultRepository;
import com.hyrrapp.modules.company.repository.VerificationBulkOperationRepository;
import com.hyrrapp.modules.company.repository.VerificationStageRepository;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationBulkItemExecutor;
import com.hyrrapp.modules.company.service.VerificationBulkItemExecutor.ItemExecutionResult;
import com.hyrrapp.modules.company.service.impl.VerificationBulkActionServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@DisplayName("Module 19: Verification Bulk Action Service Tests")
public class VerificationBulkActionServiceTest {

    private UserRepository userRepository;
    private CompanyVerificationCaseRepository caseRepository;
    private VerificationStageRepository stageRepository;
    private VerificationBulkOperationRepository bulkOperationRepository;
    private VerificationBulkItemResultRepository bulkItemResultRepository;
    private CompanyWorkflowEngineService workflowEngine;
    private VerificationBulkItemExecutor itemExecutor;
    private VerificationBulkActionServiceImpl bulkActionService;

    private User admin;
    private User reviewer;
    private Company company1;
    private Company company2;
    private CompanyVerificationCase case1;
    private CompanyVerificationCase case2;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        caseRepository = mock(CompanyVerificationCaseRepository.class);
        stageRepository = mock(VerificationStageRepository.class);
        bulkOperationRepository = mock(VerificationBulkOperationRepository.class);
        bulkItemResultRepository = mock(VerificationBulkItemResultRepository.class);
        workflowEngine = mock(CompanyWorkflowEngineService.class);

        itemExecutor = new VerificationBulkItemExecutor(caseRepository, stageRepository, workflowEngine);
        ObjectMapper objectMapper = new ObjectMapper();

        bulkActionService = new VerificationBulkActionServiceImpl(
                userRepository,
                caseRepository,
                bulkOperationRepository,
                bulkItemResultRepository,
                itemExecutor,
                objectMapper
        );

        admin = User.builder().id(1L).email("admin@hyrr.com").role(Role.ADMIN).firstName("Admin").lastName("User").build();
        reviewer = User.builder().id(2L).email("reviewer@hyrr.com").role(Role.ADMIN).firstName("Reviewer").lastName("User").build();

        company1 = Company.builder().id(101L).name("Acme Corp").legalRegisteredName("Acme Corporation").domain("acme.com").country("US").build();
        company2 = Company.builder().id(102L).name("Beta Ltd").legalRegisteredName("Beta Limited").domain("beta.com").country("UK").build();

        case1 = CompanyVerificationCase.builder()
                .id(1L)
                .caseNumber("CASE-101")
                .company(company1)
                .ownerUser(admin)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_INFORMATION)
                .priority("MEDIUM")
                .submittedAt(LocalDateTime.now())
                .build();

        case2 = CompanyVerificationCase.builder()
                .id(2L)
                .caseNumber("CASE-102")
                .company(company2)
                .ownerUser(admin)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .currentStage(VerificationStageType.BUSINESS_REGISTRATION)
                .priority("HIGH")
                .submittedAt(LocalDateTime.now())
                .build();

        when(userRepository.findByEmail("admin@hyrr.com")).thenReturn(Optional.of(admin));
        when(userRepository.findById(2L)).thenReturn(Optional.of(reviewer));
        when(caseRepository.findById(1L)).thenReturn(Optional.of(case1));
        when(caseRepository.findById(2L)).thenReturn(Optional.of(case2));

        when(bulkOperationRepository.save(any(VerificationBulkOperation.class)))
                .thenAnswer(inv -> {
                    VerificationBulkOperation op = inv.getArgument(0);
                    if (op.getId() == null) op.setId(10L);
                    return op;
                });
    }

    @Test
    @DisplayName("Bulk Assign Reviewer: successfully assigns cases and records COMPLETED")
    void shouldBulkAssignReviewersSuccessfully() {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ASSIGN_REVIEWER)
                .caseIds(List.of(1L, 2L))
                .targetReviewerUserId(2L)
                .notes("Assigned by compliance manager")
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, "admin@hyrr.com");

        assertNotNull(response);
        assertEquals(VerificationBulkOperationStatus.COMPLETED, response.getStatus());
        assertEquals(2, response.getTotalItems());
        assertEquals(2, response.getSuccessfulItems());
        assertEquals(0, response.getFailedItems());
        assertEquals(0, response.getSkippedItems());

        verify(workflowEngine, times(1)).assignReviewer(1L, admin, reviewer);
        verify(workflowEngine, times(1)).assignReviewer(2L, admin, reviewer);
    }

    @Test
    @DisplayName("Bulk Reject: successfully rejects cases with audit reason")
    void shouldBulkRejectSuccessfully() {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.REJECT)
                .caseIds(List.of(1L, 2L))
                .reason("Inauthentic documentation submitted")
                .notes("Batch rejection")
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, "admin@hyrr.com");

        assertNotNull(response);
        assertEquals(VerificationBulkOperationStatus.COMPLETED, response.getStatus());
        assertEquals(2, response.getSuccessfulItems());

        verify(workflowEngine, times(1)).rejectCase(1L, admin, "Inauthentic documentation submitted");
        verify(workflowEngine, times(1)).rejectCase(2L, admin, "Inauthentic documentation submitted");
    }

    @Test
    @DisplayName("Bulk Request Corrections: transitions to CHANGES_REQUESTED")
    void shouldBulkRequestCorrectionsSuccessfully() {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.REQUEST_CORRECTIONS)
                .caseIds(List.of(1L))
                .reason("Articles of incorporation missing official seal")
                .category("BUSINESS_REGISTRATION")
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, "admin@hyrr.com");

        assertNotNull(response);
        assertEquals(VerificationBulkOperationStatus.COMPLETED, response.getStatus());
        assertEquals(1, response.getSuccessfulItems());

        verify(workflowEngine, times(1)).requestChangesWithCategory(
                eq(1L), eq(VerificationStageType.COMPANY_INFORMATION), eq("BUSINESS_REGISTRATION"),
                isNull(), eq("Articles of incorporation missing official seal"), any(), eq(admin)
        );
    }

    @Test
    @DisplayName("Bulk Approve: activates company when all mandatory stages completed")
    void shouldActivateCompanyWhenMandatoryStagesCompleted() {
        VerificationStage stage = VerificationStage.builder()
                .id(201L)
                .stageType(VerificationStageType.COMPANY_INFORMATION)
                .status(VerificationStageStatus.APPROVED)
                .isMandatory(true)
                .isApplicable(true)
                .build();

        when(stageRepository.findByVerificationCaseIdOrderBySequenceAsc(1L)).thenReturn(List.of(stage));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.APPROVE)
                .caseIds(List.of(1L))
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, "admin@hyrr.com");

        assertNotNull(response);
        assertEquals(VerificationBulkOperationStatus.COMPLETED, response.getStatus());
        assertEquals(1, response.getSuccessfulItems());

        verify(workflowEngine, times(1)).activateCompany(case1, admin);
    }

    @Test
    @DisplayName("Bulk Approve: fails safely when mandatory prerequisite stages are unapproved")
    void shouldFailItemWhenMandatoryStagesNotCompleted() {
        VerificationStage lockedStage = VerificationStage.builder()
                .id(201L)
                .stageType(VerificationStageType.COMPANY_INFORMATION)
                .status(VerificationStageStatus.NOT_STARTED)
                .isMandatory(true)
                .isApplicable(true)
                .build();

        when(stageRepository.findByVerificationCaseIdOrderBySequenceAsc(1L)).thenReturn(List.of(lockedStage));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.APPROVE)
                .caseIds(List.of(1L))
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, "admin@hyrr.com");

        assertNotNull(response);
        assertEquals(VerificationBulkOperationStatus.FAILED, response.getStatus());
        assertEquals(0, response.getSuccessfulItems());
        assertEquals(1, response.getFailedItems());
        assertTrue(response.getResults().get(0).getMessage().contains("cannot bypass mandatory workflow"));
    }

    @Test
    @DisplayName("Idempotency: duplicate request with same key returns existing operation")
    void shouldReturnCachedOperationForDuplicateIdempotencyKey() {
        VerificationBulkOperation existingOp = VerificationBulkOperation.builder()
                .id(50L)
                .operationId("BOP-EXISTING-123")
                .action(VerificationBulkActionType.REJECT)
                .status(VerificationBulkOperationStatus.COMPLETED)
                .totalItems(1)
                .successfulItems(1)
                .initiatedByEmail("admin@hyrr.com")
                .idempotencyKey("IDEMP-KEY-999")
                .createdAt(LocalDateTime.now())
                .itemResults(Collections.emptyList())
                .build();

        when(bulkOperationRepository.findByIdempotencyKeyAndInitiatedByEmail("IDEMP-KEY-999", "admin@hyrr.com"))
                .thenReturn(Optional.of(existingOp));

        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.REJECT)
                .caseIds(List.of(1L))
                .reason("Test duplicate")
                .idempotencyKey("IDEMP-KEY-999")
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, "admin@hyrr.com");

        assertEquals("BOP-EXISTING-123", response.getOperationId());
        verify(caseRepository, never()).findById(anyLong());
    }

    @Test
    @DisplayName("Bulk Escalate: escalates priority and logs audit event")
    void shouldBulkEscalateSuccessfully() {
        BulkActionRequest request = BulkActionRequest.builder()
                .action(VerificationBulkActionType.ESCALATE)
                .caseIds(List.of(1L, 2L))
                .reason("Priority client registration escalation")
                .build();

        BulkOperationResponse response = bulkActionService.executeBulkAction(request, "admin@hyrr.com");

        assertEquals(VerificationBulkOperationStatus.COMPLETED, response.getStatus());
        assertEquals(2, response.getSuccessfulItems());

        verify(workflowEngine, times(1)).escalateCase(1L, admin, "Priority client registration escalation");
        verify(workflowEngine, times(1)).escalateCase(2L, admin, "Priority client registration escalation");
    }

    @Test
    @DisplayName("Bulk Export: exports selected cases as formatted CSV")
    void shouldExportSelectedCasesAsCsv() {
        when(caseRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(case1, case2));

        BulkExportRequest exportReq = BulkExportRequest.builder()
                .caseIds(List.of(1L, 2L))
                .build();

        byte[] csvBytes = bulkActionService.exportCases(exportReq, "admin@hyrr.com");
        String csv = new String(csvBytes, StandardCharsets.UTF_8);

        assertTrue(csv.startsWith("Case Number,Company Name,Legal Name"));
        assertTrue(csv.contains("CASE-101"));
        assertTrue(csv.contains("Acme Corp"));
        assertTrue(csv.contains("CASE-102"));
        assertTrue(csv.contains("Beta Ltd"));
    }

    @Test
    @DisplayName("Eligible Reviewers: lists administrative reviewers with active case counts")
    void shouldListEligibleReviewersWithActiveCounts() {
        when(userRepository.findAll()).thenReturn(List.of(admin, reviewer));
        when(caseRepository.findAll()).thenReturn(List.of(case1, case2));

        List<ReviewerSummaryDto> reviewers = bulkActionService.getEligibleReviewers("admin@hyrr.com");

        assertNotNull(reviewers);
        assertEquals(2, reviewers.size());
        assertTrue(reviewers.stream().anyMatch(r -> r.getEmail().equals("admin@hyrr.com")));
        assertTrue(reviewers.stream().anyMatch(r -> r.getEmail().equals("reviewer@hyrr.com")));
    }
}
