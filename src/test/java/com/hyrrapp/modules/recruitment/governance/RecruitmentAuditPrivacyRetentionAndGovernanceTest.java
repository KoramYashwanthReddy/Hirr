package com.hyrrapp.modules.recruitment.governance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.recruitment.consumer.RecruitmentAuditProjectionConsumer;
import com.hyrrapp.modules.recruitment.governance.controller.RecruitmentAuditAndGovernanceController;
import com.hyrrapp.modules.recruitment.governance.dto.*;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentAuditLog;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentLegalHold;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentPrivacyRequest;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentRetentionPolicy;
import com.hyrrapp.modules.recruitment.governance.enums.*;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentAuditLogRepository;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentLegalHoldRepository;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentPrivacyRequestRepository;
import com.hyrrapp.modules.recruitment.governance.repository.RecruitmentRetentionPolicyRepository;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentAuditLogService;
import com.hyrrapp.modules.recruitment.governance.service.RecruitmentPrivacyAndRetentionService;
import com.hyrrapp.modules.recruitment.governance.service.impl.RecruitmentAuditLogServiceImpl;
import com.hyrrapp.modules.recruitment.governance.service.impl.RecruitmentPrivacyAndRetentionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecruitmentAuditPrivacyRetentionAndGovernanceTest {

    @Mock
    private RecruitmentAuditLogRepository auditLogRepository;

    @Mock
    private RecruitmentPrivacyRequestRepository privacyRequestRepository;

    @Mock
    private RecruitmentRetentionPolicyRepository retentionPolicyRepository;

    @Mock
    private RecruitmentLegalHoldRepository legalHoldRepository;

    @Mock
    private JobApplicationRepository jobApplicationRepository;

    @Mock
    private UserRepository userRepository;

    private ObjectMapper objectMapper;
    private RecruitmentAuditLogServiceImpl auditLogService;
    private RecruitmentPrivacyAndRetentionServiceImpl privacyService;
    private RecruitmentAuditAndGovernanceController controller;
    private RecruitmentAuditProjectionConsumer projectionConsumer;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        auditLogService = new RecruitmentAuditLogServiceImpl(auditLogRepository, objectMapper);
        privacyService = new RecruitmentPrivacyAndRetentionServiceImpl(
                privacyRequestRepository,
                retentionPolicyRepository,
                legalHoldRepository,
                auditLogService,
                jobApplicationRepository,
                userRepository
        );
        controller = new RecruitmentAuditAndGovernanceController(auditLogService, privacyService);
        projectionConsumer = new RecruitmentAuditProjectionConsumer();
        ReflectionTestUtils.setField(projectionConsumer, "auditLogService", auditLogService);
    }

    // ==========================================
    // 1. AUDIT LOGGING & HASH CHAINING TESTS
    // ==========================================
    @Nested
    @DisplayName("Audit Logging and SHA-256 Hash Chaining Tests")
    class AuditLoggingAndHashChainingTests {

        @Test
        @DisplayName("recordAuditEvent: should use GENESIS previousHash for first entry in tenant")
        void recordAuditEvent_FirstEntry_UsesGenesis() {
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(101L)).thenReturn(Optional.empty());
            when(auditLogRepository.save(any(RecruitmentAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

            RecruitmentAuditLog entry = RecruitmentAuditLog.builder()
                    .eventRef("EVT-001")
                    .eventType("JOB_OFFER_ACCEPTED")
                    .actorType(AuditActorType.CANDIDATE.name())
                    .actorEmail("candidate@test.com")
                    .tenantId(101L)
                    .resourceType("JOB_OFFER")
                    .resourceId(501L)
                    .action("OFFER_ACCEPT")
                    .outcome("SUCCESS")
                    .timestamp(LocalDateTime.of(2026, 10, 29, 10, 0))
                    .build();

            RecruitmentAuditLog saved = auditLogService.recordAuditEvent(entry);

            assertThat(saved.getPreviousHash()).isEqualTo(RecruitmentAuditLogServiceImpl.GENESIS_HASH);
            assertThat(saved.getIntegrityHash()).isNotNull().hasSize(64);
            verify(auditLogRepository).save(entry);
        }

        @Test
        @DisplayName("recordAuditEvent: should link to preceding entry's integrityHash")
        void recordAuditEvent_SubsequentEntry_LinksPreviousHash() {
            RecruitmentAuditLog preceding = RecruitmentAuditLog.builder()
                    .id(1L)
                    .eventRef("EVT-001")
                    .integrityHash("a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2")
                    .build();

            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(101L)).thenReturn(Optional.of(preceding));
            when(auditLogRepository.save(any(RecruitmentAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

            RecruitmentAuditLog entry = RecruitmentAuditLog.builder()
                    .eventRef("EVT-002")
                    .eventType("PRE_HIRE_VERIFIED")
                    .actorType(AuditActorType.RECRUITER.name())
                    .actorEmail("recruiter@test.com")
                    .tenantId(101L)
                    .resourceType("PRE_HIRE_CASE")
                    .resourceId(701L)
                    .action("VERIFY")
                    .outcome("SUCCESS")
                    .timestamp(LocalDateTime.of(2026, 10, 29, 10, 5))
                    .build();

            RecruitmentAuditLog saved = auditLogService.recordAuditEvent(entry);

            assertThat(saved.getPreviousHash()).isEqualTo(preceding.getIntegrityHash());
            assertThat(saved.getIntegrityHash()).isNotNull().isNotEqualTo(preceding.getIntegrityHash());
        }

        @Test
        @DisplayName("logEvent: should redact passwords, secrets, tokens from metadata")
        void logEvent_RedactsSensitiveMetadata() {
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());
            when(auditLogRepository.save(any(RecruitmentAuditLog.class))).thenAnswer(inv -> inv.getArgument(0));

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("candidateName", "John Doe");
            metadata.put("apiKey", "super-secret-key-12345");
            metadata.put("authToken", "Bearer jwt-token-xyz");
            metadata.put("password", "p@ssword!");

            RecruitmentAuditLog result = auditLogService.logEvent(
                    200L,
                    "APPLICATION_SUBMITTED",
                    AuditActorType.CANDIDATE,
                    15L,
                    "john@test.com",
                    "JOB_APPLICATION",
                    120L,
                    "SUBMIT",
                    "SUCCESS",
                    AuditDataClassification.RESTRICTED_PII,
                    "Application submitted with attachments",
                    metadata,
                    "CORR-123"
            );

            assertThat(result.getSanitizedMetadata()).contains("John Doe");
            assertThat(result.getSanitizedMetadata()).doesNotContain("super-secret-key-12345");
            assertThat(result.getSanitizedMetadata()).doesNotContain("Bearer jwt-token-xyz");
            assertThat(result.getSanitizedMetadata()).doesNotContain("p@ssword!");
            assertThat(result.getSanitizedMetadata()).contains("[REDACTED]");
        }

        @Test
        @DisplayName("verifyAuditChainIntegrity: returns valid report when chain is unbroken")
        void verifyAuditChainIntegrity_ValidChain() {
            LocalDateTime t1 = LocalDateTime.of(2026, 10, 29, 10, 0);
            LocalDateTime t2 = LocalDateTime.of(2026, 10, 29, 10, 5);

            RecruitmentAuditLog log1 = RecruitmentAuditLog.builder()
                    .id(1L)
                    .eventRef("REF-1")
                    .actorEmail("user1@test.com")
                    .action("ACTION_1")
                    .resourceType("RES")
                    .resourceId(10L)
                    .outcome("SUCCESS")
                    .timestamp(t1)
                    .previousHash(RecruitmentAuditLogServiceImpl.GENESIS_HASH)
                    .build();
            log1.setIntegrityHash(auditLogService.calculateHash(log1, log1.getPreviousHash()));

            RecruitmentAuditLog log2 = RecruitmentAuditLog.builder()
                    .id(2L)
                    .eventRef("REF-2")
                    .actorEmail("user2@test.com")
                    .action("ACTION_2")
                    .resourceType("RES")
                    .resourceId(10L)
                    .outcome("SUCCESS")
                    .timestamp(t2)
                    .previousHash(log1.getIntegrityHash())
                    .build();
            log2.setIntegrityHash(auditLogService.calculateHash(log2, log2.getPreviousHash()));

            when(auditLogRepository.findByTenantIdOrderByIdAsc(101L)).thenReturn(List.of(log1, log2));

            AuditIntegrityReportDto report = auditLogService.verifyAuditChainIntegrity(101L);

            assertThat(report.isValid()).isTrue();
            assertThat(report.getTotalRecordsEvaluated()).isEqualTo(2);
            assertThat(report.getBrokenLinksCount()).isEqualTo(0);
            assertThat(report.getCorruptedEventRefs()).isEmpty();
            assertThat(report.getHeadHash()).isEqualTo(log2.getIntegrityHash());
        }

        @Test
        @DisplayName("verifyAuditChainIntegrity: flags corruption when hash is tampered")
        void verifyAuditChainIntegrity_DetectsTamperedHash() {
            RecruitmentAuditLog log1 = RecruitmentAuditLog.builder()
                    .id(1L)
                    .eventRef("REF-1")
                    .actorEmail("user1@test.com")
                    .action("ACTION_1")
                    .resourceType("RES")
                    .resourceId(10L)
                    .outcome("SUCCESS")
                    .timestamp(LocalDateTime.of(2026, 10, 29, 10, 0))
                    .previousHash(RecruitmentAuditLogServiceImpl.GENESIS_HASH)
                    .integrityHash("tampered-hash-value-0000000000000000000000000000000000000000")
                    .build();

            when(auditLogRepository.findByTenantIdOrderByIdAsc(101L)).thenReturn(List.of(log1));

            AuditIntegrityReportDto report = auditLogService.verifyAuditChainIntegrity(101L);

            assertThat(report.isValid()).isFalse();
            assertThat(report.getBrokenLinksCount()).isEqualTo(1);
            assertThat(report.getCorruptedEventRefs()).contains("REF-1");
        }
    }

    // ==========================================
    // 2. PRIVACY REQUEST (DSAR) WORKFLOW TESTS
    // ==========================================
    @Nested
    @DisplayName("Candidate Privacy Request & DSAR Tests")
    class CandidatePrivacyTests {

        @Test
        @DisplayName("submitPrivacyRequest: EXPORT request generates secure download URL and 7-day expiration")
        void submitPrivacyRequest_Export_GeneratesUrl() {
            when(legalHoldRepository.existsByScopeTypeAndTargetIdAndStatus(eq(LegalHoldScopeType.CANDIDATE), eq(50L), eq(LegalHoldStatus.ACTIVE)))
                    .thenReturn(false);
            when(privacyRequestRepository.save(any(RecruitmentPrivacyRequest.class)))
                    .thenAnswer(inv -> {
                        RecruitmentPrivacyRequest req = inv.getArgument(0);
                        req.setId(10L);
                        return req;
                    });
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            CandidatePrivacyRequestDto result = privacyService.submitPrivacyRequest(50L, "candidate@test.com", 1L, PrivacyRequestType.EXPORT);

            assertThat(result.getRequestRef()).startsWith("PRV-");
            assertThat(result.getStatus()).isEqualTo(PrivacyRequestStatus.COMPLETED);
            assertThat(result.getExportFileUrl()).contains("/api/candidate/privacy/export?ref=");
            assertThat(result.getExportExpiresAt()).isAfter(LocalDateTime.now().plusDays(6));
            assertThat(result.getLegalHoldBlocked()).isFalse();
        }

        @Test
        @DisplayName("submitPrivacyRequest: DELETION request is blocked under review if candidate is under active legal hold")
        void submitPrivacyRequest_Deletion_BlockedByLegalHold() {
            when(legalHoldRepository.existsByScopeTypeAndTargetIdAndStatus(eq(LegalHoldScopeType.CANDIDATE), eq(77L), eq(LegalHoldStatus.ACTIVE)))
                    .thenReturn(true);
            when(privacyRequestRepository.save(any(RecruitmentPrivacyRequest.class)))
                    .thenAnswer(inv -> {
                        RecruitmentPrivacyRequest req = inv.getArgument(0);
                        req.setId(11L);
                        return req;
                    });
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            CandidatePrivacyRequestDto result = privacyService.submitPrivacyRequest(77L, "held@test.com", 1L, PrivacyRequestType.DELETION);

            assertThat(result.getStatus()).isEqualTo(PrivacyRequestStatus.UNDER_REVIEW);
            assertThat(result.getLegalHoldBlocked()).isTrue();
            assertThat(result.getRejectionReason()).contains("Active legal hold");
        }

        @Test
        @DisplayName("exportCandidatePersonalData: exports applications excluding internal recruiter notes and deliberation")
        void exportCandidatePersonalData_ExcludesInternalDeliberations() {
            User user = User.builder().id(50L).email("jane@test.com").firstName("Jane").lastName("Doe").name("Jane Doe").build();
            when(userRepository.findById(50L)).thenReturn(Optional.of(user));

            JobApplication app = JobApplication.builder()
                    .id(101L)
                    .userId(50L)
                    .companyName("Acme Corp")
                    .jobTitle("Senior Backend Engineer")
                    .status(ApplicationStatus.APPLIED)
                    .candidateNameSnapshot("Jane Doe")
                    .candidateEmailSnapshot("jane@test.com")
                    .candidatePhoneSnapshot("+1-555-0199")
                    .formAnswersJson("{\"yearsExperience\": 8}")
                    .notes("CONFIDENTIAL INTERNAL INTERVIEWER NOTES: Candidate struggled with algorithm Q2")
                    .build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(50L)).thenReturn(List.of(app));
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            CandidateDataExportDto exportDto = privacyService.exportCandidatePersonalData(50L, 1L);

            assertThat(exportDto.getCandidateEmail()).isEqualTo("jane@test.com");
            assertThat(exportDto.getApplications()).hasSize(1);
            Map<String, Object> appData = exportDto.getApplications().get(0);
            assertThat(appData.get("jobTitle")).isEqualTo("Senior Backend Engineer");
            assertThat(appData.get("candidateEmail")).isEqualTo("jane@test.com");
            // Deliberately verify notes are NOT in the export map
            assertThat(appData).doesNotContainKey("notes");
            assertThat(exportDto.getComplianceMetadata()).containsEntry("internalDeliberationsRedacted", true);
        }

        @Test
        @DisplayName("processCandidateDeletion: anonymizes application snapshots and notes when no legal hold")
        void processCandidateDeletion_AnonymizesData() {
            RecruitmentPrivacyRequest request = RecruitmentPrivacyRequest.builder()
                    .id(1L)
                    .requestRef("PRV-DEL-01")
                    .candidateId(88L)
                    .candidateEmail("target@test.com")
                    .tenantId(2L)
                    .requestType(PrivacyRequestType.DELETION)
                    .status(PrivacyRequestStatus.PENDING)
                    .build();

            when(privacyRequestRepository.findByRequestRef("PRV-DEL-01")).thenReturn(Optional.of(request));
            when(legalHoldRepository.existsByScopeTypeAndTargetIdAndStatus(eq(LegalHoldScopeType.CANDIDATE), eq(88L), eq(LegalHoldStatus.ACTIVE)))
                    .thenReturn(false);

            JobApplication app = JobApplication.builder()
                    .id(202L)
                    .userId(88L)
                    .candidateNameSnapshot("Target User")
                    .candidateEmailSnapshot("target@test.com")
                    .candidatePhoneSnapshot("123-456-7890")
                    .notes("Detailed internal notes")
                    .build();

            when(jobApplicationRepository.findByUserIdOrderByCreatedAtDesc(88L)).thenReturn(List.of(app));
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            CandidatePrivacyRequestDto processed = privacyService.processCandidateDeletion("PRV-DEL-01", "dpo@company.com");

            assertThat(processed.getStatus()).isEqualTo(PrivacyRequestStatus.COMPLETED);
            assertThat(app.getCandidateNameSnapshot()).isEqualTo("[ANONYMIZED_CANDIDATE]");
            assertThat(app.getCandidateEmailSnapshot()).contains("anonymized-88@anonymized.local");
            assertThat(app.getCandidatePhoneSnapshot()).isEqualTo("[REDACTED]");
            assertThat(app.getNotes()).isEqualTo("[REDACTED_PURSUANT_TO_GDPR_ERASURE]");
            assertThat(app.getFormAnswersJson()).isEqualTo("{}");
            verify(jobApplicationRepository).save(app);
        }
    }

    // ==========================================
    // 3. LEGAL HOLD MANAGEMENT TESTS
    // ==========================================
    @Nested
    @DisplayName("Legal Hold Management Tests")
    class LegalHoldTests {

        @Test
        @DisplayName("placeLegalHold: creates active hold and records audit log")
        void placeLegalHold_CreatesActiveHold() {
            when(legalHoldRepository.save(any(RecruitmentLegalHold.class))).thenAnswer(inv -> {
                RecruitmentLegalHold h = inv.getArgument(0);
                h.setId(5L);
                return h;
            });
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            LegalHoldRequestDto req = LegalHoldRequestDto.builder()
                    .title("Pending EEOC Inquest")
                    .reasonCode("LITIGATION_HOLD")
                    .scopeType(LegalHoldScopeType.CANDIDATE)
                    .targetId(123L)
                    .build();

            LegalHoldDto result = privacyService.placeLegalHold(req, "legal-counsel@hyrrapp.internal");

            assertThat(result.getHoldRef()).startsWith("HLD-");
            assertThat(result.getTitle()).isEqualTo("Pending EEOC Inquest");
            assertThat(result.getStatus()).isEqualTo(LegalHoldStatus.ACTIVE);
            assertThat(result.getPlacedByEmail()).isEqualTo("legal-counsel@hyrrapp.internal");
        }

        @Test
        @DisplayName("releaseLegalHold: lifts hold and updates status to RELEASED")
        void releaseLegalHold_LiftsHold() {
            RecruitmentLegalHold existing = RecruitmentLegalHold.builder()
                    .id(5L)
                    .holdRef("HLD-12345678")
                    .title("Old Subpoena")
                    .scopeType(LegalHoldScopeType.CANDIDATE)
                    .targetId(123L)
                    .status(LegalHoldStatus.ACTIVE)
                    .build();

            when(legalHoldRepository.findByHoldRef("HLD-12345678")).thenReturn(Optional.of(existing));
            when(legalHoldRepository.save(any(RecruitmentLegalHold.class))).thenAnswer(inv -> inv.getArgument(0));
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            LegalHoldDto released = privacyService.releaseLegalHold("HLD-12345678", "general-counsel@hyrrapp.internal");

            assertThat(released.getStatus()).isEqualTo(LegalHoldStatus.RELEASED);
            assertThat(released.getReleasedByEmail()).isEqualTo("general-counsel@hyrrapp.internal");
            assertThat(released.getReleasedAt()).isNotNull();
        }
    }

    // ==========================================
    // 4. RETENTION POLICY & SWEEP ENGINE TESTS
    // ==========================================
    @Nested
    @DisplayName("Retention Policy and Sweep Execution Tests")
    class RetentionPolicyTests {

        @Test
        @DisplayName("executeRetentionSweep: anonymizes rejected applications older than retention period")
        void executeRetentionSweep_AnonymizesExpiredApplications() {
            RecruitmentRetentionPolicy policy = RecruitmentRetentionPolicy.builder()
                    .id(1L)
                    .dataCategory("UNSUCCESSFUL_APPLICATIONS")
                    .retentionDurationDays(365)
                    .action("ANONYMIZE")
                    .isActive(true)
                    .build();

            when(retentionPolicyRepository.findByIsActiveTrue()).thenReturn(List.of(policy));

            JobApplication oldRejected = JobApplication.builder()
                    .id(301L)
                    .userId(90L)
                    .appliedDate(LocalDate.now().minusDays(400))
                    .status(ApplicationStatus.REJECTED)
                    .candidateNameSnapshot("Old Candidate")
                    .build();

            when(jobApplicationRepository.findAll()).thenReturn(List.of(oldRejected));
            when(legalHoldRepository.existsByScopeTypeAndTargetIdAndStatus(any(), any(), any())).thenReturn(false);
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            RetentionExecutionSummaryDto summary = privacyService.executeRetentionSweep();

            assertThat(summary.getTotalEvaluated()).isEqualTo(1);
            assertThat(summary.getTotalAnonymized()).isEqualTo(1);
            assertThat(oldRejected.getCandidateNameSnapshot()).isEqualTo("[ANONYMIZED_RETENTION]");
            assertThat(oldRejected.getNotes()).isEqualTo("[ANONYMIZED_AFTER_RETENTION_EXPIRY]");
            verify(jobApplicationRepository).save(oldRejected);
        }

        @Test
        @DisplayName("executeRetentionSweep: protects applications with active legal hold from retention expiry")
        void executeRetentionSweep_ProtectsRecordsUnderLegalHold() {
            RecruitmentRetentionPolicy policy = RecruitmentRetentionPolicy.builder()
                    .id(1L)
                    .dataCategory("UNSUCCESSFUL_APPLICATIONS")
                    .retentionDurationDays(365)
                    .action("ANONYMIZE")
                    .isActive(true)
                    .build();

            when(retentionPolicyRepository.findByIsActiveTrue()).thenReturn(List.of(policy));

            JobApplication oldRejected = JobApplication.builder()
                    .id(302L)
                    .userId(91L)
                    .appliedDate(LocalDate.now().minusDays(500))
                    .status(ApplicationStatus.REJECTED)
                    .candidateNameSnapshot("Protected Candidate")
                    .build();

            when(jobApplicationRepository.findAll()).thenReturn(List.of(oldRejected));
            // Simulate active legal hold on application 302
            when(legalHoldRepository.existsByScopeTypeAndTargetIdAndStatus(eq(LegalHoldScopeType.JOB_APPLICATION), eq(302L), eq(LegalHoldStatus.ACTIVE)))
                    .thenReturn(true);
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            RetentionExecutionSummaryDto summary = privacyService.executeRetentionSweep();

            assertThat(summary.getTotalEvaluated()).isEqualTo(1);
            assertThat(summary.getTotalAnonymized()).isEqualTo(0);
            assertThat(summary.getTotalProtectedByLegalHold()).isEqualTo(1);
            assertThat(oldRejected.getCandidateNameSnapshot()).isEqualTo("Protected Candidate");
            verify(jobApplicationRepository, never()).save(oldRejected);
        }
    }

    // ==========================================
    // 5. CONSUMER INTEGRATION TESTS
    // ==========================================
    @Nested
    @DisplayName("Audit Projection Consumer Integration Tests")
    class ConsumerIntegrationTests {

        @Test
        @DisplayName("consumer supports canonical recruitment domain events")
        void consumerSupportsEvents() {
            assertThat(projectionConsumer.supports(EventType.APPLICATION_STATUS_CHANGED)).isTrue();
            assertThat(projectionConsumer.supports(EventType.INTERVIEW_COMPLETED)).isTrue();
            assertThat(projectionConsumer.supports(EventType.JOB_OFFER_ACCEPTED)).isTrue();
            assertThat(projectionConsumer.supports(EventType.HIRING_DECISION_APPROVED)).isTrue();
            assertThat(projectionConsumer.supports(EventType.PRE_HIRE_VERIFICATION_COMPLETED)).isTrue();
            assertThat(projectionConsumer.supports(EventType.FINAL_HIRING_CONFIRMED)).isTrue();
            assertThat(projectionConsumer.supports(EventType.RECRUITMENT_COMMUNICATION_SENT)).isTrue();
        }

        @Test
        @DisplayName("consumer records audit log and memory projection on event reception")
        void consumerRecordsAuditEvent() {
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            EventEnvelope<Map<String, Object>> envelope = EventEnvelope.<Map<String, Object>>builder()
                    .eventId("EVT-TEST-123")
                    .eventType(EventType.JOB_OFFER_ACCEPTED.name())
                    .tenantId(42L)
                    .aggregateType("JOB_OFFER")
                    .aggregateId("99")
                    .occurredAt(java.time.Instant.now())
                    .payload(Map.of("candidateId", 101L, "title", "Principal Architect"))
                    .correlationId("CORR-42")
                    .build();

            projectionConsumer.processEvent(envelope);

            assertThat(projectionConsumer.hasRecordedEvent("EVT-TEST-123")).isTrue();
            assertThat(projectionConsumer.getAuditSummary("EVT-TEST-123")).contains("Tenant=42");
            verify(auditLogRepository).save(any(RecruitmentAuditLog.class));
        }
    }

    // ==========================================
    // 6. CONTROLLER API ENDPOINT TESTS
    // ==========================================
    @Nested
    @DisplayName("Recruitment Audit and Governance Controller Tests")
    class ControllerTests {

        @Test
        @DisplayName("GET /api/v1/recruitment/governance/audit/integrity returns HTTP 200 with integrity report")
        void getIntegrityReport_Returns200() {
            when(auditLogRepository.findByTenantIdOrderByIdAsc(10L)).thenReturn(Collections.emptyList());

            ResponseEntity<ApiResponse<AuditIntegrityReportDto>> response = controller.verifyIntegrity(10L);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().isValid()).isTrue();
        }

        @Test
        @DisplayName("POST /api/v1/recruitment/governance/legal-holds places hold successfully")
        void placeLegalHold_Returns200() {
            when(legalHoldRepository.save(any(RecruitmentLegalHold.class))).thenAnswer(inv -> {
                RecruitmentLegalHold hold = inv.getArgument(0);
                hold.setId(1L);
                return hold;
            });
            when(auditLogRepository.findTopByTenantIdOrderByIdDesc(anyLong())).thenReturn(Optional.empty());

            LegalHoldRequestDto req = LegalHoldRequestDto.builder()
                    .title("Audit Hold")
                    .reasonCode("REGULATORY")
                    .scopeType(LegalHoldScopeType.TENANT)
                    .targetId(5L)
                    .build();

            ResponseEntity<ApiResponse<LegalHoldDto>> response = controller.placeLegalHold(req, null);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().getTitle()).isEqualTo("Audit Hold");
        }

        @Test
        @DisplayName("GET /api/v1/recruitment/governance/audit/logs returns paginated audit records")
        void searchAuditLogs_ReturnsPaginated() {
            RecruitmentAuditLog logEntry = RecruitmentAuditLog.builder()
                    .id(1L)
                    .eventRef("REF-A")
                    .eventType("EVENT")
                    .actorType("ADMIN")
                    .actorEmail("admin@test.com")
                    .action("TEST")
                    .outcome("SUCCESS")
                    .build();

            Page<RecruitmentAuditLog> pageResult = new PageImpl<>(List.of(logEntry));
            when(auditLogRepository.searchAuditLogs(anyLong(), any(), any(), any(), any(), any(), any()))
                    .thenReturn(pageResult);

            ResponseEntity<ApiResponse<PageResponse<RecruitmentAuditLogDto>>> response =
                    controller.searchAuditLogs(1L, null, null, null, null, null, 0, 10);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody().getData().getContent()).hasSize(1);
        }
    }
}