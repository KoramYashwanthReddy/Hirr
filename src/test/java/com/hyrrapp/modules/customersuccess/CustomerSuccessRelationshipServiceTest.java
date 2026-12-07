package com.hyrrapp.modules.customersuccess;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import com.hyrrapp.modules.customersuccess.entity.*;
import com.hyrrapp.modules.customersuccess.repository.*;
import com.hyrrapp.modules.customersuccess.service.CustomerSuccessOwnerResolver;
import com.hyrrapp.modules.customersuccess.service.CustomerFollowUpService;
import com.hyrrapp.modules.customersuccess.service.impl.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class CustomerSuccessRelationshipServiceTest {

    @Mock
    private CompanyRelationshipRepository relationshipRepository;
    @Mock
    private RelationshipOwnershipHistoryRepository ownershipHistoryRepository;
    @Mock
    private CompanyRepository companyRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CustomerSuccessOwnerResolver ownerResolver;
    @Mock
    private CustomerObjectiveRepository objectiveRepository;
    @Mock
    private CustomerInteractionRepository interactionRepository;
    @Mock
    private RelationshipHealthAssessmentRepository healthRepository;
    @Mock
    private RelationshipRiskRepository riskRepository;
    @Mock
    private CustomerFollowUpActivityRepository followUpRepository;

    @InjectMocks
    private CustomerSuccessRelationshipServiceImpl relationshipService;

    private CustomerObjectiveServiceImpl objectiveService;
    private CustomerInteractionServiceImpl interactionService;
    private RelationshipHealthServiceImpl healthService;
    private RelationshipRiskServiceImpl riskService;
    private CustomerFollowUpServiceImpl followUpService;

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        objectiveService = new CustomerObjectiveServiceImpl(objectiveRepository, relationshipRepository);
        interactionService = new CustomerInteractionServiceImpl(interactionRepository, relationshipRepository);
        healthService = new RelationshipHealthServiceImpl(healthRepository, relationshipRepository);
        riskService = new RelationshipRiskServiceImpl(riskRepository, relationshipRepository);
        followUpService = new CustomerFollowUpServiceImpl(followUpRepository, relationshipRepository, userRepository);

        adminPrincipal = new UserPrincipal(
                1L, "Admin", "User", "admin@hyrrapp.com", "password",
                Role.ADMIN, true, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
        );

        auditorPrincipal = new UserPrincipal(
                2L, "Auditor", "User", "auditor@hyrrapp.com", "password",
                Role.SUPPORT_AUDITOR, true, List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR"))
        );
    }

    @Test
    @DisplayName("CS-01: Successfully create relationship for canonical company")
    void testCreateRelationship_Success() {
        Company mockCompany = Company.builder().id(100L).name("Acme Global Corp").build();
        when(companyRepository.findById(100L)).thenReturn(Optional.of(mockCompany));
        when(relationshipRepository.existsByCompanyId(100L)).thenReturn(false);
        when(relationshipRepository.save(any(CompanyRelationshipEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateCompanyRelationshipRequest request = CreateCompanyRelationshipRequest.builder()
                .companyId(100L)
                .segment("ENTERPRISE")
                .priority("HIGH")
                .relationshipSummary("Strategic enterprise tier account")
                .build();

        CompanyRelationshipDto created = relationshipService.createRelationship(request, adminPrincipal);

        assertNotNull(created);
        assertEquals(100L, created.getCompanyId());
        assertEquals("Acme Global Corp", created.getCompanyName());
        assertEquals("ACTIVE", created.getRelationshipStatus());
        assertEquals("ENTERPRISE", created.getSegment());
        assertEquals("HIGH", created.getPriority());
        assertTrue(created.getRelationshipId().startsWith("CSR-"));
    }

    @Test
    void createRelationshipUsesCanonicalOwnerAndRejectsUnassignedOwner() {
        Company company = Company.builder().id(100L).name("Acme").build();
        when(companyRepository.findById(100L)).thenReturn(Optional.of(company));
        when(ownerResolver.resolve(20L, 100L)).thenReturn(
                new CustomerSuccessOwnerResolver.Owner(20L, "Real Manager", "real@example.test"));
        when(relationshipRepository.save(any(CompanyRelationshipEntity.class))).thenAnswer(i -> i.getArgument(0));

        var request = CreateCompanyRelationshipRequest.builder().companyId(100L)
                .assignedOwnerId(20L).assignedOwnerName("Spoofed")
                .assignedOwnerEmail("spoofed@example.test").build();
        var result = relationshipService.createRelationship(request, adminPrincipal);
        assertEquals("Real Manager", result.getAssignedOwnerName());
        assertEquals("real@example.test", result.getAssignedOwnerEmail());

        when(ownerResolver.resolve(20L, 100L)).thenThrow(new AccessDeniedException("No active assignment"));
        assertThrows(AccessDeniedException.class, () -> relationshipService.createRelationship(request, adminPrincipal));
        verify(relationshipRepository, times(1)).save(any(CompanyRelationshipEntity.class));
    }

    @Test
    @DisplayName("CS-02: Prevent duplicate customer-success relationship for same company")
    void testCreateRelationship_DuplicateCompany_ThrowsException() {
        Company mockCompany = Company.builder().id(100L).name("Acme Global Corp").build();
        when(companyRepository.findById(100L)).thenReturn(Optional.of(mockCompany));
        when(relationshipRepository.existsByCompanyId(100L)).thenReturn(true);

        CreateCompanyRelationshipRequest request = CreateCompanyRelationshipRequest.builder()
                .companyId(100L)
                .build();

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                relationshipService.createRelationship(request, adminPrincipal)
        );

        assertTrue(ex.getMessage().contains("already exists for company"));
        verify(relationshipRepository, never()).save(any());
    }

    @Test
    @DisplayName("CS-03: Enforce strict lifecycle transitions (ACTIVE -> AT_RISK -> OFFBOARDED, rejecting terminal transitions)")
    void testLifecycleTransitions() {
        CompanyRelationshipEntity entity = CompanyRelationshipEntity.builder()
                .relationshipId("CSR-1001")
                .companyId(100L)
                .companyName("Test Corp")
                .relationshipStatus("ACTIVE")
                .build();

        when(relationshipRepository.findByRelationshipId("CSR-1001")).thenReturn(Optional.of(entity));
        when(relationshipRepository.save(any(CompanyRelationshipEntity.class))).thenAnswer(i -> i.getArgument(0));

        // Valid transition: ACTIVE -> AT_RISK
        UpdateCompanyRelationshipRequest req1 = UpdateCompanyRelationshipRequest.builder()
                .relationshipStatus("AT_RISK")
                .build();
        CompanyRelationshipDto dto1 = relationshipService.updateRelationship("CSR-1001", req1, adminPrincipal);
        assertEquals("AT_RISK", dto1.getRelationshipStatus());

        // Valid transition: AT_RISK -> OFFBOARDED
        UpdateCompanyRelationshipRequest req2 = UpdateCompanyRelationshipRequest.builder()
                .relationshipStatus("OFFBOARDED")
                .build();
        CompanyRelationshipDto dto2 = relationshipService.updateRelationship("CSR-1001", req2, adminPrincipal);
        assertEquals("OFFBOARDED", dto2.getRelationshipStatus());

        // Invalid transition: OFFBOARDED -> ACTIVE (terminal state)
        UpdateCompanyRelationshipRequest req3 = UpdateCompanyRelationshipRequest.builder()
                .relationshipStatus("ACTIVE")
                .build();
        assertThrows(IllegalStateException.class, () ->
                relationshipService.updateRelationship("CSR-1001", req3, adminPrincipal)
        );
    }

    @Test
    @DisplayName("CS-04: Assigning owner updates relationship and logs ownership history")
    void testAssignOwner_RecordsHistory() {
        CompanyRelationshipEntity entity = CompanyRelationshipEntity.builder()
                .relationshipId("CSR-1001")
                .companyId(100L)
                .companyName("Test Corp")
                .assignedOwnerId(10L)
                .assignedOwnerName("Previous Owner")
                .build();

        when(relationshipRepository.findByRelationshipId("CSR-1001")).thenReturn(Optional.of(entity));
        when(relationshipRepository.save(any(CompanyRelationshipEntity.class))).thenAnswer(i -> i.getArgument(0));
        when(ownerResolver.resolve(20L, 100L)).thenReturn(new CustomerSuccessOwnerResolver.Owner(20L, "New CSM Lead", "csm@example.test"));

        AssignRelationshipOwnerRequest request = AssignRelationshipOwnerRequest.builder()
                .newOwnerId(20L)
                .newOwnerName("New CSM Lead")
                .reassignmentReason("Coverage realignment")
                .build();

        CompanyRelationshipDto updated = relationshipService.assignOwner("CSR-1001", request, adminPrincipal);

        assertEquals(20L, updated.getAssignedOwnerId());
        assertEquals("New CSM Lead", updated.getAssignedOwnerName());
        assertEquals("csm@example.test", updated.getAssignedOwnerEmail());
        verify(ownershipHistoryRepository, times(1)).save(any(RelationshipOwnershipHistoryEntity.class));
    }

    @Test
    void repeatedOwnerAssignmentDoesNotCreateAnotherHistoryRecord() {
        var entity = CompanyRelationshipEntity.builder().relationshipId("CSR-1001")
                .companyId(100L).assignedOwnerId(20L).assignedOwnerName("Real Manager").build();
        when(relationshipRepository.findByRelationshipId("CSR-1001")).thenReturn(Optional.of(entity));
        when(ownerResolver.resolve(20L, 100L)).thenReturn(
                new CustomerSuccessOwnerResolver.Owner(20L, "Real Manager", "real@example.test"));

        var request = AssignRelationshipOwnerRequest.builder().newOwnerId(20L).build();
        assertEquals(20L, relationshipService.assignOwner("CSR-1001", request, adminPrincipal).getAssignedOwnerId());
        verify(relationshipRepository, never()).save(any());
        verifyNoInteractions(ownershipHistoryRepository);
    }

    @Test
    @DisplayName("CS-05: Create and complete customer objectives with timestamps")
    void testCustomerObjectives_Lifecycle() {
        CompanyRelationshipEntity entity = CompanyRelationshipEntity.builder()
                .relationshipId("CSR-1001")
                .companyId(100L)
                .build();
        when(relationshipRepository.findByRelationshipId("CSR-1001")).thenReturn(Optional.of(entity));
        when(objectiveRepository.save(any(CustomerObjectiveEntity.class))).thenAnswer(i -> i.getArgument(0));

        CreateCustomerObjectiveRequest createReq = CreateCustomerObjectiveRequest.builder()
                .title("Complete SOC2 Integration")
                .targetDate(LocalDateTime.now().plusDays(30))
                .build();

        CustomerObjectiveDto objective = objectiveService.createObjective("CSR-1001", createReq, adminPrincipal);
        assertNotNull(objective);
        assertEquals("NOT_STARTED", objective.getStatus());

        CustomerObjectiveEntity objEntity = CustomerObjectiveEntity.builder()
                .objectiveId(objective.getObjectiveId())
                .relationshipId("CSR-1001")
                .companyId(100L)
                .title("Complete SOC2 Integration")
                .status("NOT_STARTED")
                .build();
        when(objectiveRepository.findByObjectiveId(objective.getObjectiveId())).thenReturn(Optional.of(objEntity));

        UpdateCustomerObjectiveRequest updateReq = UpdateCustomerObjectiveRequest.builder()
                .status("COMPLETED")
                .completionNotes("SOC2 audit passed successfully")
                .build();

        CustomerObjectiveDto completed = objectiveService.updateObjective(objective.getObjectiveId(), updateReq, adminPrincipal);
        assertEquals("COMPLETED", completed.getStatus());
        assertNotNull(completed.getCompletedAt());
    }

    @Test
    @DisplayName("CS-06: Customer interaction updates relationship lastInteractionAt")
    void testCustomerInteraction_UpdatesLastInteraction() {
        CompanyRelationshipEntity entity = CompanyRelationshipEntity.builder()
                .relationshipId("CSR-1001")
                .companyId(100L)
                .build();
        when(relationshipRepository.findByRelationshipId("CSR-1001")).thenReturn(Optional.of(entity));
        when(interactionRepository.save(any(CustomerInteractionEntity.class))).thenAnswer(i -> i.getArgument(0));

        CreateCustomerInteractionRequest request = CreateCustomerInteractionRequest.builder()
                .interactionType("BUSINESS_REVIEW")
                .subject("Q4 Strategic Cadence Review")
                .summary("Reviewed executive roadmap, usage milestones, and renewals.")
                .internalNotes("Customer requested custom SLA terms.")
                .followUpRequired(true)
                .followUpDate(LocalDateTime.now().plusDays(7))
                .build();

        CustomerInteractionDto dto = interactionService.recordInteraction("CSR-1001", request, adminPrincipal);
        assertNotNull(dto);
        assertEquals("BUSINESS_REVIEW", dto.getInteractionType());
        assertNotNull(entity.getLastInteractionAt());
        assertNotNull(entity.getNextFollowUpAt());
        verify(relationshipRepository, times(1)).save(entity);
    }

    @Test
    @DisplayName("CS-07: Health assessment creates immutable record and updates relationship health")
    void testHealthAssessment_PreservesHistory() {
        CompanyRelationshipEntity entity = CompanyRelationshipEntity.builder()
                .relationshipId("CSR-1001")
                .companyId(100L)
                .healthStatus("HEALTHY")
                .build();
        when(relationshipRepository.findByRelationshipId("CSR-1001")).thenReturn(Optional.of(entity));
        when(healthRepository.save(any(RelationshipHealthAssessmentEntity.class))).thenAnswer(i -> i.getArgument(0));

        CreateHealthAssessmentRequest request = CreateHealthAssessmentRequest.builder()
                .healthStatus("NEEDS_ATTENTION")
                .assessmentSummary("Executive sponsor left company, product adoption dipped 15%")
                .contributingFactors("Executive turnover; Ticket escalation")
                .build();

        RelationshipHealthAssessmentDto assessment = healthService.createAssessment("CSR-1001", request, adminPrincipal);
        assertNotNull(assessment);
        assertEquals("NEEDS_ATTENTION", assessment.getHealthStatus());
        assertEquals("NEEDS_ATTENTION", entity.getHealthStatus());
        verify(healthRepository, times(1)).save(any());
        verify(relationshipRepository, times(1)).save(entity);
    }

    @Test
    @DisplayName("CS-08: Follow-up overdue detection and Auditor Zero-Mutation Guard")
    void testFollowUpOverdueAndAuditorGuard() {
        CompanyRelationshipEntity entity = CompanyRelationshipEntity.builder()
                .relationshipId("CSR-1001")
                .companyId(100L)
                .build();
        when(relationshipRepository.findByRelationshipId("CSR-1001")).thenReturn(Optional.of(entity));
        when(followUpRepository.save(any(CustomerFollowUpActivityEntity.class))).thenAnswer(i -> i.getArgument(0));

        LocalDateTime pastDate = LocalDateTime.now().minusDays(2);
        CreateFollowUpActivityRequest request = CreateFollowUpActivityRequest.builder()
                .title("Submit security questionnaire")
                .dueDate(pastDate)
                .priority("HIGH")
                .assignedOwnerId(10L)
                .build();

        CustomerFollowUpActivityDto followUp = followUpService.createFollowUp("CSR-1001", request, adminPrincipal);
        assertTrue(followUp.isOverdue(), "Past due follow-up must be flagged as isOverdue = true");

        // Auditor Zero-Mutation Guard Verification
        SupportSecurityEvaluator securityEvaluator = new SupportSecurityEvaluator(null, null, null, null);
        assertTrue(securityEvaluator.canViewCustomerSuccess(auditorPrincipal), "Auditor must be permitted to view customer success records");
        assertTrue(securityEvaluator.canViewInternalCustomerNotes(auditorPrincipal), "Auditor must be permitted to view internal notes for audits");
        assertFalse(securityEvaluator.canManageCustomerSuccess(auditorPrincipal), "Auditor must be BLOCKED from mutating customer success relationships");
        assertFalse(securityEvaluator.canAssignCustomerSuccessOwner(auditorPrincipal), "Auditor must be BLOCKED from assigning owners");
        assertFalse(securityEvaluator.canManageCustomerObjectives(auditorPrincipal), "Auditor must be BLOCKED from mutating customer objectives");
        assertFalse(securityEvaluator.canManageCustomerHealth(auditorPrincipal), "Auditor must be BLOCKED from mutating health assessments");
        assertFalse(securityEvaluator.canManageCustomerRisks(auditorPrincipal), "Auditor must be BLOCKED from mutating risks");
        assertFalse(securityEvaluator.canManageCustomerFollowUps(auditorPrincipal), "Auditor must be BLOCKED from mutating follow-ups");
    }
}
