package com.hyrrapp.modules.company;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class VerificationPersistenceRepositoryTest {

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyVerificationCaseRepository caseRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private VerificationCaseSlaTrackerRepository slaTrackerRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private VerificationStageRepository stageRepository;

    @Autowired
    private VerificationDocumentRepository documentRepository;

    @Autowired
    private VerificationReviewRepository reviewRepository;

    @Autowired
    private VerificationAuditEventRepository auditEventRepository;

    @Autowired
    private VerificationWorkflowDefinitionRepository workflowDefRepository;

    @Autowired
    private VerificationWorkflowVersionRepository workflowVersionRepository;

    private Company companyA;
    private Company companyB;
    private User ownerA;
    private User ownerB;
    private User complianceReviewer;
    private VerificationWorkflowVersion activeVersion;

    @BeforeEach
    public void setup() {
        String runId = UUID.randomUUID().toString().substring(0, 8);

        ownerA = userRepository.save(User.builder()
                .firstName("Alice")
                .lastName("Owner")
                .name("Alice Owner")
                .email("alice-" + runId + "@comp-a.com")
                .password("hash123")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        ownerB = userRepository.save(User.builder()
                .firstName("Bob")
                .lastName("Owner")
                .name("Bob Owner")
                .email("bob-" + runId + "@comp-b.com")
                .password("hash123")
                .role(Role.COMPANY_OWNER)
                .active(true)
                .build());

        complianceReviewer = userRepository.save(User.builder()
                .firstName("Carol")
                .lastName("Compliance")
                .name("Carol Reviewer")
                .email("carol-" + runId + "@hyrrapp.com")
                .password("hash123")
                .role(Role.SUPER_ADMIN)
                .active(true)
                .build());

        companyA = companyRepository.save(Company.builder()
                .name("Company Alpha " + runId)
                .legalRegisteredName("Company Alpha Ltd")
                .domain("comp-alpha-" + runId + ".com")
                .status("PENDING_VERIFICATION")
                .verificationStatus("DRAFT")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Company Beta " + runId)
                .legalRegisteredName("Company Beta Ltd")
                .domain("comp-beta-" + runId + ".com")
                .status("PENDING_VERIFICATION")
                .verificationStatus("DRAFT")
                .build());

        VerificationWorkflowDefinition def = workflowDefRepository.save(VerificationWorkflowDefinition.builder()
                .workflowKey("enterprise-" + runId)
                .name("Enterprise Verification " + runId)
                .description("Default enterprise workflow")
                .status("ACTIVE")
                .activeVersion(1)
                .build());

        activeVersion = workflowVersionRepository.save(VerificationWorkflowVersion.builder()
                .workflowDefinition(def)
                .versionNumber(1)
                .status("PUBLISHED")
                .publishedAt(LocalDateTime.now().minusDays(1))
                .build());
    }

    @Test
    @DisplayName("Deleting an assigned reviewer keeps the case and clears its reviewer reference")
    void deletingAssignedReviewerSetsReviewerReferenceNull() {
        CompanyVerificationCase verificationCase = caseRepository.saveAndFlush(CompanyVerificationCase.builder()
                .caseNumber("CASE-REVIEWER-" + UUID.randomUUID())
                .company(companyA)
                .ownerUser(ownerA)
                .assignedReviewer(complianceReviewer)
                .submittedAt(LocalDateTime.now())
                .build());

        Long reviewerId = complianceReviewer.getId();
        entityManager.flush();
        entityManager.clear();
        userRepository.deleteById(reviewerId);
        userRepository.flush();
        entityManager.clear();

        CompanyVerificationCase reloaded = caseRepository.findById(verificationCase.getId()).orElseThrow();
        assertNull(reloaded.getAssignedReviewer(), "Deleting a reviewer must preserve the case and unassign the reviewer");
    }

    @Test
    @DisplayName("Deleting a case owner removes the dependent company verification case")
    void deletingCaseOwnerCascadesToVerificationCase() {
        CompanyVerificationCase verificationCase = caseRepository.saveAndFlush(CompanyVerificationCase.builder()
                .caseNumber("CASE-OWNER-" + UUID.randomUUID())
                .company(companyA)
                .ownerUser(ownerA)
                .submittedAt(LocalDateTime.now())
                .build());
        VerificationCaseSlaTracker tracker = slaTrackerRepository.saveAndFlush(VerificationCaseSlaTracker.builder()
                .verificationCase(verificationCase)
                .slaStartTime(LocalDateTime.now())
                .slaDeadline(LocalDateTime.now().plusHours(8))
                .build());
        Long caseId = verificationCase.getId();
        Long trackerId = tracker.getId();
        Long ownerId = ownerA.getId();

        entityManager.flush();
        entityManager.clear();
        userRepository.deleteById(ownerId);
        userRepository.flush();
        entityManager.clear();

        assertFalse(caseRepository.existsById(caseId), "The existing owner_user_id ON DELETE CASCADE constraint must remove the case");
        assertFalse(slaTrackerRepository.existsById(trackerId), "Case-owned SLA tracking data must be removed with its case");
    }

    @Test
    @DisplayName("Deleting a company removes its verification case and departments as declared by the schema")
    void deletingCompanyCascadesToDependents() {
        CompanyVerificationCase verificationCase = caseRepository.saveAndFlush(CompanyVerificationCase.builder()
                .caseNumber("CASE-COMPANY-" + UUID.randomUUID())
                .company(companyA)
                .ownerUser(ownerA)
                .submittedAt(LocalDateTime.now())
                .build());
        VerificationCaseSlaTracker tracker = slaTrackerRepository.saveAndFlush(VerificationCaseSlaTracker.builder()
                .verificationCase(verificationCase)
                .slaStartTime(LocalDateTime.now())
                .slaDeadline(LocalDateTime.now().plusHours(8))
                .build());
        Department department = departmentRepository.saveAndFlush(Department.builder()
                .company(companyA)
                .name("Engineering")
                .code("E" + UUID.randomUUID().toString().substring(0, 9))
                .build());
        Long caseId = verificationCase.getId();
        Long trackerId = tracker.getId();

        companyRepository.delete(companyA);
        companyRepository.flush();
        entityManager.clear();

        assertFalse(caseRepository.existsById(caseId), "The existing company_id ON DELETE CASCADE constraint must remove the case");
        assertFalse(slaTrackerRepository.existsById(trackerId), "Case-owned SLA tracking data must be removed with its case");
        assertFalse(departmentRepository.existsById(department.getId()),
                "The existing departments.company_id ON DELETE CASCADE constraint must remove dependent departments");
    }

    @Test
    @DisplayName("Verify Case Persistence with Workflow Version, Status, and Timestamps")
    public void testCasePersistenceWithWorkflowVersion() {
        CompanyVerificationCase vCase = CompanyVerificationCase.builder()
                .caseNumber("CASE-2026-TEST01")
                .company(companyA)
                .ownerUser(ownerA)
                .workflowVersion(activeVersion)
                .workflowVersionId(activeVersion.getId())
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .submittedAt(LocalDateTime.now())
                .build();

        CompanyVerificationCase saved = caseRepository.save(vCase);
        assertNotNull(saved.getId());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        assertEquals(0L, saved.getVersion()); // Optimistic lock @Version starts at 0

        // Test relationship retrieval
        Optional<CompanyVerificationCase> loaded = caseRepository.findById(saved.getId());
        assertTrue(loaded.isPresent());
        assertEquals("CASE-2026-TEST01", loaded.get().getCaseNumber());
        assertEquals(companyA.getId(), loaded.get().getCompany().getId());
        assertNotNull(loaded.get().getWorkflowVersion());
        assertEquals(activeVersion.getId(), loaded.get().getWorkflowVersion().getId());

        // Test workflow version queries
        List<CompanyVerificationCase> byVer = caseRepository.findByWorkflowVersionId(activeVersion.getId());
        assertFalse(byVer.isEmpty());
        long count = caseRepository.countByWorkflowVersionId(activeVersion.getId());
        assertTrue(count >= 1);
    }

    @Test
    @DisplayName("Verify Stage Execution Persistence with Prerequisites and Data")
    public void testStageExecutionPersistence() {
        CompanyVerificationCase vCase = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-2026-STAGE01")
                .company(companyA)
                .ownerUser(ownerA)
                .workflowVersion(activeVersion)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .currentStage(VerificationStageType.COMPANY_IDENTITY)
                .build());

        VerificationStage stage1 = stageRepository.save(VerificationStage.builder()
                .verificationCase(vCase)
                .stageKey("COMPANY_IDENTITY")
                .stageName("Company Identity & Registration")
                .stageType(VerificationStageType.COMPANY_IDENTITY)
                .sequence(1)
                .status(VerificationStageStatus.COMPLETED)
                .isMandatory(true)
                .isApplicable(true)
                .stageData("{\"cin\":\"U12345MH2026PTC999999\",\"legalName\":\"Company Alpha\"}")
                .submittedAt(LocalDateTime.now().minusHours(2))
                .reviewedAt(LocalDateTime.now().minusHours(1))
                .reviewedBy(complianceReviewer)
                .reviewNotes("Identity documents authenticated")
                .build());

        VerificationStage stage2 = stageRepository.save(VerificationStage.builder()
                .verificationCase(vCase)
                .stageKey("LEGAL_REPRESENTATIVE")
                .stageName("Authorized Signatory")
                .stageType(VerificationStageType.AUTHORIZED_REPRESENTATIVE)
                .sequence(2)
                .status(VerificationStageStatus.IN_PROGRESS)
                .isMandatory(true)
                .isApplicable(true)
                .build());

        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        assertEquals(2, stages.size());
        assertEquals(1, stages.get(0).getSequence());
        assertEquals(2, stages.get(1).getSequence());
        assertEquals(VerificationStageStatus.COMPLETED, stages.get(0).getStatus());
        assertEquals("U12345MH2026PTC999999", stages.get(0).getStageData().contains("U12345") ? "U12345MH2026PTC999999" : null);

        // Find by case ID and stage key
        Optional<VerificationStage> foundKey = stageRepository.findByVerificationCaseIdAndStageKey(vCase.getId(), "COMPANY_IDENTITY");
        assertTrue(foundKey.isPresent());
        assertEquals(stage1.getId(), foundKey.get().getId());
    }

    @Test
    @DisplayName("Verify Evidence Metadata Persistence and Tenant-Scoped Queries")
    public void testEvidenceMetadataPersistenceAndIsolation() {
        CompanyVerificationCase caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-2026-DOC-A")
                .company(companyA)
                .ownerUser(ownerA)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .build());

        VerificationStage stageA = stageRepository.save(VerificationStage.builder()
                .verificationCase(caseA)
                .stageKey("COMPANY_IDENTITY")
                .stageName("Company Identity")
                .stageType(VerificationStageType.COMPANY_IDENTITY)
                .sequence(1)
                .status(VerificationStageStatus.UNDER_REVIEW)
                .build());

        VerificationDocument docA = documentRepository.save(VerificationDocument.builder()
                .verificationCase(caseA)
                .verificationStage(stageA)
                .documentType(VerificationDocumentType.CERTIFICATE_OF_INCORPORATION)
                .evidenceCategory("INCORPORATION")
                .originalFileName("certificate_of_inc.pdf")
                .mimeType("application/pdf")
                .fileSize(204850L)
                .checksum("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .storageReference("secure://companies/alpha/docs/doc-101.enc")
                .uploadedBy(ownerA)
                .status(VerificationDocumentStatus.SUBMITTED)
                .validationStatus("VALID")
                .isArchived(false)
                .versionNumber(1)
                .build());

        assertNotNull(docA.getId());
        assertNotNull(docA.getUploadedAt());

        // Stage-scoped retrieval
        List<VerificationDocument> stageDocs = documentRepository.findByVerificationStageId(stageA.getId());
        assertEquals(1, stageDocs.size());
        assertEquals("certificate_of_inc.pdf", stageDocs.get(0).getOriginalFileName());
        assertEquals("INCORPORATION", stageDocs.get(0).getEvidenceCategory());

        // Company A scoped retrieval
        List<VerificationDocument> compADocs = documentRepository.findByVerificationCaseCompanyIdOrderByUploadedAtDesc(companyA.getId());
        assertEquals(1, compADocs.size());

        // Security check: Company B cannot access Company A's evidence
        Optional<VerificationDocument> crossTenantDoc = documentRepository.findByIdAndVerificationCaseCompanyId(docA.getId(), companyB.getId());
        assertTrue(crossTenantDoc.isEmpty(), "Cross-tenant evidence retrieval MUST return empty!");

        List<VerificationDocument> compBDocs = documentRepository.findByVerificationCaseCompanyIdOrderByUploadedAtDesc(companyB.getId());
        assertTrue(compBDocs.isEmpty(), "Company B must have zero evidence files!");
    }

    @Test
    @DisplayName("Verify Review Decision Persistence and Applicant Feedback Separation")
    public void testReviewDecisionPersistence() {
        CompanyVerificationCase vCase = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-2026-REV-01")
                .company(companyA)
                .ownerUser(ownerA)
                .status(VerificationCaseStatus.ACTION_REQUIRED)
                .build());

        VerificationStage stage = stageRepository.save(VerificationStage.builder()
                .verificationCase(vCase)
                .stageKey("TAX_GST")
                .stageName("Tax & GST Verification")
                .stageType(VerificationStageType.TAX_IDENTIFICATION)
                .sequence(3)
                .status(VerificationStageStatus.ACTION_REQUIRED)
                .build());

        VerificationReview review = reviewRepository.save(VerificationReview.builder()
                .verificationCase(vCase)
                .verificationStage(stage)
                .reviewer(complianceReviewer)
                .action("ACTION_REQUIRED")
                .decisionType("REQUEST_CORRECTIONS")
                .stageType(VerificationStageType.TAX_IDENTIFICATION)
                .stageKey("TAX_GST")
                .internalNotes("GST certificate is blurred; verified active on GST portal but requires clean statutory document.")
                .applicantFeedback("Please re-upload a clear, legible PDF copy of your GSTIN registration certificate.")
                .notes("GST certificate is blurred; verified active on GST portal")
                .reason("Legibility of statutory document")
                .build());

        assertNotNull(review.getId());
        assertNotNull(review.getCreatedAt());

        // Stage-scoped review lookup
        List<VerificationReview> stageReviews = reviewRepository.findByVerificationStageIdOrderByCreatedAtDesc(stage.getId());
        assertEquals(1, stageReviews.size());
        assertEquals("REQUEST_CORRECTIONS", stageReviews.get(0).getDecisionType());
        assertEquals("Please re-upload a clear, legible PDF copy of your GSTIN registration certificate.", stageReviews.get(0).getApplicantFeedback());

        // Company isolation check
        List<VerificationReview> compAReviews = reviewRepository.findByVerificationCaseCompanyIdOrderByCreatedAtDesc(companyA.getId());
        assertEquals(1, compAReviews.size());

        List<VerificationReview> compBReviews = reviewRepository.findByVerificationCaseCompanyIdOrderByCreatedAtDesc(companyB.getId());
        assertTrue(compBReviews.isEmpty(), "Company B must not see Company A's review decisions!");
    }

    @Test
    @DisplayName("Verify Audit Event and Transition History Persistence")
    public void testAuditEventTransitionHistoryPersistence() {
        CompanyVerificationCase vCase = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-2026-AUDIT-01")
                .company(companyA)
                .ownerUser(ownerA)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .build());

        VerificationStage stage = stageRepository.save(VerificationStage.builder()
                .verificationCase(vCase)
                .stageKey("DOMAIN_VALIDATION")
                .stageName("Domain & Work Email")
                .stageType(VerificationStageType.DOMAIN_VERIFICATION)
                .sequence(4)
                .status(VerificationStageStatus.UNDER_REVIEW)
                .build());

        VerificationAuditEvent event1 = auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .verificationStage(stage)
                .actorEmail(ownerA.getEmail())
                .actorId(ownerA.getId())
                .actorType("USER")
                .action("STAGE_SUBMITTED")
                .stage("DOMAIN_VALIDATION")
                .previousStatus("IN_PROGRESS")
                .newStatus("SUBMITTED")
                .details("Submitted domain verification with DNS TXT record evidence.")
                .correlationId("REQ-abc12345")
                .build());

        VerificationAuditEvent event2 = auditEventRepository.save(VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .verificationStage(stage)
                .actorEmail(complianceReviewer.getEmail())
                .actorId(complianceReviewer.getId())
                .actorType("REVIEWER")
                .action("STAGE_APPROVED")
                .stage("DOMAIN_VALIDATION")
                .previousStatus("UNDER_REVIEW")
                .newStatus("COMPLETED")
                .reason("DNS TXT token validated successfully")
                .details("Domain ownership confirmed via DNS query.")
                .correlationId("REQ-def67890")
                .build());

        List<VerificationAuditEvent> events = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(vCase.getId());
        assertEquals(2, events.size());
        assertEquals("STAGE_APPROVED", events.get(0).getAction());
        assertEquals("STAGE_SUBMITTED", events.get(1).getAction());
        assertEquals("REVIEWER", events.get(0).getActorType());
        assertEquals("REQ-def67890", events.get(0).getCorrelationId());

        // Tenant-scoped lookup
        List<VerificationAuditEvent> compAEvents = auditEventRepository.findByVerificationCaseCompanyIdOrderByCreatedAtDesc(companyA.getId());
        assertEquals(2, compAEvents.size());

        List<VerificationAuditEvent> compBEvents = auditEventRepository.findByVerificationCaseCompanyIdOrderByCreatedAtDesc(companyB.getId());
        assertTrue(compBEvents.isEmpty(), "Company B must not see Company A's audit transitions!");
    }

    @Test
    @DisplayName("Verify Case Reopening Metadata Persistence")
    public void testCaseReopeningMetadataPersistence() {
        LocalDateTime now = LocalDateTime.now();
        CompanyVerificationCase vCase = CompanyVerificationCase.builder()
                .caseNumber("CASE-2026-REOPEN-01")
                .company(companyA)
                .ownerUser(ownerA)
                .status(VerificationCaseStatus.APPROVED)
                .reopenedAt(now)
                .reopenedBy(complianceReviewer.getEmail())
                .reopenedReason("Annual statutory compliance reverification required")
                .decisionReason("Reopened by compliance officer for annual audit")
                .finalDecisionAt(now.minusMonths(6))
                .build();

        CompanyVerificationCase saved = caseRepository.save(vCase);
        assertNotNull(saved.getId());

        CompanyVerificationCase loaded = caseRepository.findById(saved.getId()).orElseThrow();
        assertEquals(complianceReviewer.getEmail(), loaded.getReopenedBy());
        assertEquals("Annual statutory compliance reverification required", loaded.getReopenedReason());
        assertNotNull(loaded.getReopenedAt());
        assertNotNull(loaded.getFinalDecisionAt());
    }

    @Test
    @DisplayName("Verify Company-Scoped Tenant Isolation for Case Queries")
    public void testTenantIsolationForCases() {
        CompanyVerificationCase caseA = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-TENANT-A")
                .company(companyA)
                .ownerUser(ownerA)
                .status(VerificationCaseStatus.UNDER_REVIEW)
                .build());

        CompanyVerificationCase caseB = caseRepository.save(CompanyVerificationCase.builder()
                .caseNumber("CASE-TENANT-B")
                .company(companyB)
                .ownerUser(ownerB)
                .status(VerificationCaseStatus.DRAFT)
                .build());

        // Company A querying by companyId
        Optional<CompanyVerificationCase> foundA = caseRepository.findByCompanyId(companyA.getId());
        assertTrue(foundA.isPresent());
        assertEquals("CASE-TENANT-A", foundA.get().getCaseNumber());

        // Company A cannot query Company B's case using findByIdAndCompanyId
        Optional<CompanyVerificationCase> crossTenant = caseRepository.findByIdAndCompanyId(caseB.getId(), companyA.getId());
        assertTrue(crossTenant.isEmpty(), "Company A must not be able to retrieve Company B's case by ID!");

        // Case Number tenant isolation
        Optional<CompanyVerificationCase> crossNum = caseRepository.findByCaseNumberAndCompanyId("CASE-TENANT-B", companyA.getId());
        assertTrue(crossNum.isEmpty(), "Company A must not be able to retrieve Company B's case by case number!");
    }
}
