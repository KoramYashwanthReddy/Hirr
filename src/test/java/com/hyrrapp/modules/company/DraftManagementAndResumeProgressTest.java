package com.hyrrapp.modules.company;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.VerificationDraftConflictException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationStateMachineService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 17: Draft Management, Resume Progress & Stage Prerequisite Validation Integration Suite")
public class DraftManagementAndResumeProgressTest {

    @Autowired
    private VerificationStateMachineService stateMachineService;

    @Autowired
    private CompanyWorkflowEngineService workflowEngine;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private VerificationStageRepository stageRepository;

    @Autowired
    private VerificationWorkflowVersionRepository workflowVersionRepository;

    @Autowired
    private UserRepository userRepository;

    private User ownerA;
    private User adminA;
    private User recruiterA;
    private User ownerB;
    private Company companyA;
    private Company companyB;
    private CompanyVerificationCase caseA;
    private CompanyVerificationCase caseB;

    @BeforeEach
    public void setup() {
        ownerA = userRepository.save(User.builder()
                .firstName("DraftOwnerA").lastName("Enterprise").name("DraftOwner Enterprise")
                .email("draft-owner-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        adminA = userRepository.save(User.builder()
                .firstName("DraftAdminA").lastName("Enterprise").name("DraftAdmin Enterprise")
                .email("draft-admin-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.COMPANY_ADMIN).active(true).build());

        recruiterA = userRepository.save(User.builder()
                .firstName("DraftRecruiterA").lastName("Enterprise").name("DraftRecruiter Enterprise")
                .email("draft-recruiter-a-" + UUID.randomUUID() + "@corp-a.com")
                .password("hash").role(Role.RECRUITER).active(true).build());

        ownerB = userRepository.save(User.builder()
                .firstName("DraftOwnerB").lastName("Foreign").name("DraftOwner Foreign")
                .email("draft-owner-b-" + UUID.randomUUID() + "@corp-b.com")
                .password("hash").role(Role.COMPANY_OWNER).active(true).build());

        companyA = companyRepository.save(Company.builder()
                .name("Alpha Enterprise Solutions")
                .legalRegisteredName("Alpha Enterprise Solutions Private Limited")
                .businessRegistrationNo("U72200KA2021PTC998877")
                .taxIdEin("AAACA9988A")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("alpha-enterprise.com")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(ownerA).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(adminA).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA).user(recruiterA).role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M17-A-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyA).ownerUser(ownerA)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY).build());
        workflowEngine.initializeDefaultStages(caseA);

        companyB = companyRepository.save(Company.builder()
                .name("Beta Logistics Group")
                .legalRegisteredName("Beta Logistics Private Limited")
                .businessRegistrationNo("U12345MH2022PTC112233")
                .taxIdEin("BBBCB1122B")
                .companyType("PRIVATE_LIMITED")
                .country("India")
                .domain("beta-logistics.com")
                .status("UNDER_VERIFICATION")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB).user(ownerB).role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE).build());

        caseB = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("HIRR-M17-B-" + UUID.randomUUID().toString().substring(0, 6))
                .company(companyB).ownerUser(ownerB)
                .status(VerificationCaseStatus.SUBMITTED)
                .currentStage(VerificationStageType.COMPANY_IDENTITY).build());
        workflowEngine.initializeDefaultStages(caseB);
    }

    // =========================================================================
    // 1. DRAFT PERSISTENCE & RESTORATION
    // =========================================================================

    @Test
    @DisplayName("01. Save incomplete draft persists data, updates lastSavedAt, and returns authoritative state")
    public void test01_saveIncompleteDraftPersistsAndReturnsAuthoritativeState() {
        // Start stage
        stateMachineService.startStage(companyA.getId(), "COMPANY_IDENTITY", ownerA.getEmail());

        // Save incomplete draft
        String incompletePayload = "{\"legalName\":\"Alpha Enterprise Incomplete\",\"brandName\":\"Alpha\"}";
        StageExecutionDto savedDto = stateMachineService.saveStageData(
                companyA.getId(), "COMPANY_IDENTITY", incompletePayload, null, ownerA.getEmail());

        assertNotNull(savedDto);
        assertEquals("IN_PROGRESS", savedDto.getStatus());
        assertTrue(savedDto.getIsDraftSaved());
        assertNotNull(savedDto.getLastSavedAt());
        assertNotNull(savedDto.getVersion());

        // Reload directly from database
        VerificationStage persistedStage = stageRepository
                .findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY")
                .orElseThrow();
        assertEquals(incompletePayload, persistedStage.getStageData());
        assertEquals(VerificationStageStatus.IN_PROGRESS, persistedStage.getStatus());
    }

    @Test
    @DisplayName("02. Resume after simulated logout/login restores persisted draft and last saved stage")
    public void test02_resumeProgressAfterSimulatedLogoutLogin() {
        stateMachineService.startStage(companyA.getId(), "COMPANY_IDENTITY", ownerA.getEmail());
        String draftData = "{\"legalName\":\"Alpha Enterprise Restored\",\"brandName\":\"Alpha Brand\"}";
        stateMachineService.saveStageData(companyA.getId(), "COMPANY_IDENTITY", draftData, null, ownerA.getEmail());

        // Simulate returning to the platform after session ends (new call to getActiveWorkflowForCompany)
        ActiveWorkflowCaseDto resumeWorkspace = stateMachineService.getActiveWorkflowForCompany(
                companyA.getId(), ownerA.getEmail());

        assertNotNull(resumeWorkspace);
        assertEquals("COMPANY_IDENTITY", resumeWorkspace.getLastSavedStageKey());
        assertEquals("COMPANY_IDENTITY", resumeWorkspace.getNextActionableStageKey());
        assertNotNull(resumeWorkspace.getLastSavedAt());
        assertFalse(resumeWorkspace.getRequiresAction());
        assertEquals(1, resumeWorkspace.getActionableStageCount());

        // Retrieve the specific stage draft
        StageExecutionDto reloadedStage = stateMachineService.getStageDetails(
                companyA.getId(), "COMPANY_IDENTITY", ownerA.getEmail());
        assertEquals("IN_PROGRESS", reloadedStage.getStatus());
        assertTrue(reloadedStage.getIsDraftSaved());
        assertEquals(draftData, reloadedStage.getStageData());
    }

    @Test
    @DisplayName("03. Partial draft save merges JSON fields, preserving omitted optional fields")
    public void test03_partialDraftSaveMergesAndPreservesOmittedFields() {
        stateMachineService.startStage(companyA.getId(), "COMPANY_IDENTITY", ownerA.getEmail());

        // Initial save with two fields
        String initialDraft = "{\"legalName\":\"Alpha Initial\",\"cinNumber\":\"U72200KA2021PTC998877\"}";
        StageExecutionDto initialResult = stateMachineService.saveStageData(
                companyA.getId(), "COMPANY_IDENTITY", initialDraft, null, ownerA.getEmail());
        Long version1 = initialResult.getVersion();

        // Partial save with only website and updated legalName, omitting cinNumber
        String partialUpdate = "{\"legalName\":\"Alpha Updated\",\"website\":\"https://alpha.com\"}";
        StageExecutionDto updatedResult = stateMachineService.saveStageData(
                companyA.getId(), "COMPANY_IDENTITY", partialUpdate, version1, ownerA.getEmail());

        // Authoritative stageData in database must contain all three keys
        VerificationStage stage = stageRepository
                .findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY")
                .orElseThrow();
        String mergedData = stage.getStageData();
        assertTrue(mergedData.contains("\"legalName\":\"Alpha Updated\""));
        assertTrue(mergedData.contains("\"cinNumber\":\"U72200KA2021PTC998877\""));
        assertTrue(mergedData.contains("\"website\":\"https://alpha.com\""));
    }

    // =========================================================================
    // 2. CONCURRENCY & CONFLICT DETECTION
    // =========================================================================

    @Test
    @DisplayName("04. Stale draft version is rejected with VerificationDraftConflictException (HTTP 409)")
    public void test04_staleRevisionThrowsConflictException() {
        stateMachineService.startStage(companyA.getId(), "COMPANY_IDENTITY", ownerA.getEmail());

        // First save
        StageExecutionDto res1 = stateMachineService.saveStageData(
                companyA.getId(), "COMPANY_IDENTITY", "{\"legalName\":\"Alpha v1\"}", null, ownerA.getEmail());
        Long currentVersion = res1.getVersion();

        // Second save by user/tab A updates to version 2
        stateMachineService.saveStageData(
                companyA.getId(), "COMPANY_IDENTITY", "{\"legalName\":\"Alpha v2\"}", currentVersion, adminA.getEmail());

        // Now user/tab B attempts to save using the stale version 1
        VerificationDraftConflictException conflict = assertThrows(
                VerificationDraftConflictException.class,
                () -> stateMachineService.saveStageData(
                        companyA.getId(), "COMPANY_IDENTITY", "{\"legalName\":\"Alpha Stale Attempt\"}", currentVersion, ownerA.getEmail())
        );

        assertEquals("COMPANY_IDENTITY", conflict.getStageKey());
        assertEquals(currentVersion, conflict.getExpectedVersion());
        assertTrue(conflict.getCurrentVersion() > currentVersion);

        // Verify the persisted stage still has v2 and was NOT overwritten by stale attempt
        VerificationStage stage = stageRepository
                .findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY")
                .orElseThrow();
        assertTrue(stage.getStageData().contains("\"Alpha v2\""));
        assertFalse(stage.getStageData().contains("Alpha Stale Attempt"));
    }

    // =========================================================================
    // 3. STAGE PREREQUISITES & SUBMISSION VALIDATION
    // =========================================================================

    @Test
    @DisplayName("05. Starting or submitting a downstream stage before prerequisites are completed is rejected")
    public void test05_prerequisiteEnforcementRejectsUnmetPrerequisites() {
        // Stage 1 (COMPANY_IDENTITY) is NOT_STARTED
        // Attempting to start Stage 2 (BUSINESS_REGISTRATION) directly must fail because COMPANY_IDENTITY is unmet
        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> stateMachineService.startStage(companyA.getId(), "BUSINESS_REGISTRATION", ownerA.getEmail())
        );
        assertTrue(ex.getMessage().contains("Prerequisite stage"));
        assertTrue(ex.getMessage().contains("COMPANY_IDENTITY"));

        // Stage 2 should remain LOCKED/NOT_STARTED and blocked
        StageExecutionDto stage2Dto = stateMachineService.getStageDetails(
                companyA.getId(), "BUSINESS_REGISTRATION", ownerA.getEmail());
        assertTrue(stage2Dto.getIsBlocked());
        assertNotNull(stage2Dto.getBlockedReason());
        assertTrue(stage2Dto.getBlockedReason().contains("Company Identity") || stage2Dto.getBlockedReason().contains("COMPANY_IDENTITY"));
    }

    @Test
    @DisplayName("06. Completing prerequisites unblocks downstream stage, allowing start, draft save, and submission")
    public void test06_completingPrerequisitesUnblocksDownstreamStage() {
        // Complete stage 1
        VerificationStage stage1 = stageRepository
                .findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY")
                .orElseThrow();
        stage1.setStatus(VerificationStageStatus.COMPLETED);
        stageRepository.save(stage1);

        // Now stage 2 (BUSINESS_REGISTRATION) can be started
        StageExecutionDto startedStage2 = stateMachineService.startStage(
                companyA.getId(), "BUSINESS_REGISTRATION", ownerA.getEmail());
        assertEquals("IN_PROGRESS", startedStage2.getStatus());
        assertFalse(startedStage2.getIsBlocked());
        assertTrue(startedStage2.getCanSaveDraft());

        // Save a draft on stage 2
        String stage2Draft = "{\"registrationNumber\":\"U72200KA2021PTC998877\"}";
        StageExecutionDto draft2 = stateMachineService.saveStageData(
                companyA.getId(), "BUSINESS_REGISTRATION", stage2Draft, null, ownerA.getEmail());
        assertTrue(draft2.getIsDraftSaved());
    }

    @Test
    @DisplayName("07. Non-applicable stages are marked NOT_APPLICABLE and do not block downstream stages")
    public void test07_nonApplicableStagesDoNotBlockDownstreamWorkflow() {
        // Mark stage 1 NOT_APPLICABLE (e.g. bypassed by applicability rules)
        VerificationStage stage1 = stageRepository
                .findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY")
                .orElseThrow();
        stage1.setStatus(VerificationStageStatus.NOT_APPLICABLE);
        stage1.setApplicable(false);
        stageRepository.save(stage1);

        // Stage 2 checkStagePrerequisites should recognize NOT_APPLICABLE and permit starting
        StageExecutionDto stage2Dto = stateMachineService.startStage(
                companyA.getId(), "BUSINESS_REGISTRATION", ownerA.getEmail());
        assertEquals("IN_PROGRESS", stage2Dto.getStatus());
    }

    @Test
    @DisplayName("08. Submitting an incomplete stage fails backend mandatory field validation")
    public void test08_submittingIncompleteStageFailsMandatoryValidation() {
        stateMachineService.startStage(companyA.getId(), "COMPANY_IDENTITY", ownerA.getEmail());

        // Save draft missing website, tradeName, industryCategory, businessType
        stateMachineService.saveStageData(
                companyA.getId(), "COMPANY_IDENTITY", "{\"legalName\":\"Alpha Inc\"}", null, ownerA.getEmail());

        BadRequestException ex = assertThrows(
                BadRequestException.class,
                () -> stateMachineService.submitStage(companyA.getId(), "COMPANY_IDENTITY", "Submitting incomplete", ownerA.getEmail())
        );
        assertTrue(ex.getMessage().contains("website") || ex.getMessage().contains("tradeName"));

        // Stage remains IN_PROGRESS and is not submitted
        VerificationStage stage = stageRepository
                .findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY")
                .orElseThrow();
        assertEquals(VerificationStageStatus.IN_PROGRESS, stage.getStatus());
    }

    @Test
    @DisplayName("09. Submitting a stage with valid fields transitions to SUBMITTED without approving case")
    public void test09_submittingStageTransitionsToSubmittedWithoutCaseApproval() {
        stateMachineService.startStage(companyA.getId(), "COMPANY_IDENTITY", ownerA.getEmail());

        // Complete all required fields
        String completeData = "{\"legalName\":\"Alpha Enterprise Solutions Private Limited\"," +
                "\"tradeName\":\"Alpha Solutions\"," +
                "\"website\":\"https://alpha-enterprise.com\"," +
                "\"industryCategory\":\"Information Technology\"," +
                "\"businessType\":\"Private Limited\"}";
        stateMachineService.saveStageData(companyA.getId(), "COMPANY_IDENTITY", completeData, null, ownerA.getEmail());

        StageExecutionDto submittedDto = stateMachineService.submitStage(
                companyA.getId(), "COMPANY_IDENTITY", "Submitting complete identity data", ownerA.getEmail());

        assertEquals("SUBMITTED", submittedDto.getStatus());
        assertNotNull(submittedDto.getSubmittedAt());

        // Case status must NOT be APPROVED
        CompanyVerificationCase reloadedCase = caseRepository.findById(caseA.getId()).orElseThrow();
        assertNotEquals(VerificationCaseStatus.APPROVED, reloadedCase.getStatus());
        // Company operational status must NOT be ACTIVE/VERIFIED
        Company company = companyRepository.findById(companyA.getId()).orElseThrow();
        assertNotEquals("VERIFIED", company.getStatus());
    }

    // =========================================================================
    // 4. AUTHORIZATION & TENANT ISOLATION
    // =========================================================================

    @Test
    @DisplayName("10. Company Admin can save drafts and resume verification progress")
    public void test10_companyAdminHasFullDraftAccess() {
        stateMachineService.startStage(companyA.getId(), "COMPANY_IDENTITY", adminA.getEmail());

        StageExecutionDto adminSave = stateMachineService.saveStageData(
                companyA.getId(), "COMPANY_IDENTITY", "{\"legalName\":\"Alpha Admin Saved\"}", null, adminA.getEmail());
        assertTrue(adminSave.getIsDraftSaved());

        ActiveWorkflowCaseDto adminWorkspace = stateMachineService.getActiveWorkflowForCompany(
                companyA.getId(), adminA.getEmail());
        assertNotNull(adminWorkspace);
        assertEquals("COMPANY_IDENTITY", adminWorkspace.getLastSavedStageKey());
    }

    @Test
    @DisplayName("11. Non-admin member (RECRUITER) is denied access to verification workspace and drafts")
    public void test11_recruiterMemberIsDeniedDraftAccess() {
        assertThrows(AccessDeniedException.class, () ->
                stateMachineService.getActiveWorkflowForCompany(companyA.getId(), recruiterA.getEmail()));

        assertThrows(AccessDeniedException.class, () ->
                stateMachineService.saveStageData(
                        companyA.getId(), "COMPANY_IDENTITY", "{\"legalName\":\"Hacked\"}", null, recruiterA.getEmail()));
    }

    @Test
    @DisplayName("12. Cross-company draft access is strictly denied (Multi-tenant isolation)")
    public void test12_crossCompanyDraftAccessIsDenied() {
        // Owner B tries to access Company A's draft
        assertThrows(AccessDeniedException.class, () ->
                stateMachineService.getActiveWorkflowForCompany(companyA.getId(), ownerB.getEmail()));

        assertThrows(AccessDeniedException.class, () ->
                stateMachineService.saveStageData(
                        companyA.getId(), "COMPANY_IDENTITY", "{\"legalName\":\"Intruder\"}", null, ownerB.getEmail()));
    }

    // =========================================================================
    // 5. RESUME CONTEXT DERIVATION
    // =========================================================================

    @Test
    @DisplayName("13. Resume context correctly identifies nextActionableStageKey and actionable counts")
    public void test13_resumeContextIdentifiesNextActionableStage() {
        // Complete stage 1
        VerificationStage stage1 = stageRepository
                .findByVerificationCaseIdAndStageKey(caseA.getId(), "COMPANY_IDENTITY")
                .orElseThrow();
        stage1.setStatus(VerificationStageStatus.COMPLETED);
        stageRepository.save(stage1);

        // Start stage 2 (BUSINESS_REGISTRATION)
        stateMachineService.startStage(companyA.getId(), "BUSINESS_REGISTRATION", ownerA.getEmail());
        stateMachineService.saveStageData(companyA.getId(), "BUSINESS_REGISTRATION", "{\"registrationNumber\":\"U72200KA2021PTC998877\"}", null, ownerA.getEmail());

        ActiveWorkflowCaseDto workspace = stateMachineService.getActiveWorkflowForCompany(
                companyA.getId(), ownerA.getEmail());

        assertEquals("BUSINESS_REGISTRATION", workspace.getNextActionableStageKey());
        assertEquals("BUSINESS_REGISTRATION", workspace.getLastSavedStageKey());
        assertTrue(workspace.getCompletedStageCount() >= 1);
        assertTrue(workspace.getActionableStageCount() >= 1);
    }
}
