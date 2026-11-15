package com.hyrrapp.modules.support.attachment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.attachment.dto.*;
import com.hyrrapp.modules.support.attachment.repository.SupportAttachmentEvidenceRepository;
import com.hyrrapp.modules.support.attachment.repository.SupportAttachmentRepository;
import com.hyrrapp.modules.support.attachment.repository.SupportRetentionPolicyRepository;
import com.hyrrapp.modules.support.attachment.service.impl.SupportEvidenceRetentionServiceImpl;
import com.hyrrapp.modules.support.attachment.storage.SupportAttachmentStorageService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportEvidenceRetentionServiceTest {

    @Mock
    private SupportAttachmentStorageService storageService;

    @Mock
    private SupportAttachmentRepository attachmentRepository;

    @Mock
    private SupportAttachmentEvidenceRepository evidenceRepository;

    @Mock
    private SupportRetentionPolicyRepository policyRepository;

    @Mock
    private SupportTicketService supportTicketService;

    private SupportEvidenceRetentionServiceImpl service;
    private ObjectMapper objectMapper;

    private static final String TEST_PAYLOAD = "CareerTrack Proof of Employment and Degree Certificate File Bytes";
    private String expectedSha256;

    @BeforeEach
    void setUp() throws Exception {
        objectMapper = new ObjectMapper();
        service = new SupportEvidenceRetentionServiceImpl(
                objectMapper,
                storageService,
                attachmentRepository,
                evidenceRepository,
                policyRepository,
                supportTicketService
        );

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(TEST_PAYLOAD.getBytes(StandardCharsets.UTF_8));
        StringBuilder hexString = new StringBuilder();
        for (byte b : hash) {
            String hex = Integer.toHexString(0xff & b);
            if (hex.length() == 1) hexString.append('0');
            hexString.append(hex);
        }
        expectedSha256 = hexString.toString();
    }

    @Test
    @DisplayName("Verify Integrity - Matching SHA-256 Checksum Returns VERIFIED")
    void verifyIntegrity_matchingChecksum_success() throws Exception {
        String attachmentId = "ATT-1001";
        SupportAttachmentDto dto = SupportAttachmentDto.builder()
                .attachmentId(attachmentId)
                .ticketReference("HIRR-7821")
                .originalFilename("certificate.pdf")
                .sanitizedFilename("certificate.pdf")
                .sha256Checksum(expectedSha256)
                .fileSize((long) TEST_PAYLOAD.getBytes(StandardCharsets.UTF_8).length)
                .mediaType("application/pdf")
                .uploaderUserId(42L)
                .uploaderEmail("candidate@example.com")
                .visibility("PUBLIC")
                .status("AVAILABLE")
                .scanStatus("VERIFIED")
                .build();

        service.registerAttachment(dto);
        when(storageService.exists(anyString())).thenReturn(true);
        when(storageService.retrieveAttachment(anyString()))
                .thenReturn(TEST_PAYLOAD.getBytes(StandardCharsets.UTF_8));
        when(storageService.calculateSha256(any(byte[].class))).thenReturn(expectedSha256);

        AttachmentIntegrityVerificationResponse response = service.verifyAttachmentIntegrity(
                attachmentId,
                101L,
                "agent@hyrrapp.com",
                true,
                null
        );

        assertThat(response).isNotNull();
        assertThat(response.isChecksumMatches()).isTrue();
        assertThat(response.getIntegrityStatus()).isEqualTo("VERIFIED");
        assertThat(response.getExpectedSha256()).isEqualTo(expectedSha256);
        assertThat(response.getActualSha256()).isEqualTo(expectedSha256);

        // Verify evidence event was recorded (accessed by support staff)
        List<SupportAttachmentEvidenceDto> evidence = service.getAttachmentEvidence(
                attachmentId,
                101L,
                "agent@hyrrapp.com",
                true,
                null
        );
        assertThat(evidence).isNotEmpty();
        assertThat(evidence.stream().anyMatch(e -> "INTEGRITY_VERIFIED".equals(e.getEventType()))).isTrue();
    }

    @Test
    @DisplayName("Verify Integrity - Checksum Mismatch Sets INTEGRITY_FAILED Without Overwriting Expected Checksum")
    void verifyIntegrity_mismatch_failsClosedWithoutOverwrite() throws Exception {
        String attachmentId = "ATT-1002";
        SupportAttachmentDto dto = SupportAttachmentDto.builder()
                .attachmentId(attachmentId)
                .ticketReference("HIRR-7821")
                .originalFilename("tampered.pdf")
                .sanitizedFilename("tampered.pdf")
                .sha256Checksum(expectedSha256)
                .fileSize(1234L)
                .mediaType("application/pdf")
                .uploaderUserId(42L)
                .uploaderEmail("candidate@example.com")
                .visibility("PUBLIC")
                .status("AVAILABLE")
                .scanStatus("VERIFIED")
                .build();

        service.registerAttachment(dto);
        String corruptedBytes = "MALICIOUS OR CORRUPTED BYTES IN STORAGE";
        when(storageService.exists(anyString())).thenReturn(true);
        when(storageService.retrieveAttachment(anyString()))
                .thenReturn(corruptedBytes.getBytes(StandardCharsets.UTF_8));
        when(storageService.calculateSha256(any(byte[].class))).thenReturn("corruptedsha256hash");

        AttachmentIntegrityVerificationResponse response = service.verifyAttachmentIntegrity(
                attachmentId,
                101L,
                "agent@hyrrapp.com",
                true,
                null
        );

        assertThat(response).isNotNull();
        assertThat(response.isChecksumMatches()).isFalse();
        assertThat(response.getIntegrityStatus()).isEqualTo("INTEGRITY_FAILED");
        assertThat(response.getExpectedSha256()).isEqualTo(expectedSha256);
        assertThat(response.getActualSha256()).isEqualTo("corruptedsha256hash");

        // Verify attachment DTO retained original sha256Checksum without silent overwrite
        assertThat(dto.getSha256Checksum()).isEqualTo(expectedSha256);
        assertThat(dto.getObservedChecksum()).isEqualTo("corruptedsha256hash");
        assertThat(dto.getIntegrityStatus()).isEqualTo("INTEGRITY_FAILED");

        // Verify evidence event captured INTEGRITY_MISMATCH
        List<SupportAttachmentEvidenceDto> evidence = service.getAttachmentEvidence(
                attachmentId,
                101L,
                "agent@hyrrapp.com",
                true,
                null
        );
        assertThat(evidence.stream().anyMatch(e -> "INTEGRITY_MISMATCH".equals(e.getEventType()))).isTrue();
    }

    @Test
    @DisplayName("Retention Policy Resolution - Precedence Hierarchy (Company > Category > Global)")
    void resolvePolicy_precedenceHierarchy() {
        // 1. Global policy
        SupportAttachmentDto globalAtt = SupportAttachmentDto.builder()
                .attachmentId("ATT-G")
                .ticketReference("HIRR-G")
                .companyId(null)
                .build();
        SupportRetentionPolicyDto polGlobal = service.resolvePolicyForAttachment(globalAtt);
        assertThat(polGlobal).isNotNull();
        assertThat(polGlobal.getScope()).isEqualTo("GLOBAL");

        // 2. Company policy overrides Category
        SupportRetentionPolicyDto acmePolicy = service.createRetentionPolicy(CreateRetentionPolicyRequest.builder()
                .name("Acme 10 Year Policy")
                .scope("COMPANY")
                .companyId("CMP-ACME")
                .retentionDays(3650)
                .expiryAction("PERMANENT_DELETE")
                .build(), "CMP-ACME");

        SupportAttachmentDto compAtt = SupportAttachmentDto.builder()
                .attachmentId("ATT-COMP")
                .ticketReference("HIRR-COMP")
                .companyId("CMP-ACME")
                .build();
        SupportRetentionPolicyDto resolvedComp = service.resolvePolicyForAttachment(compAtt);
        assertThat(resolvedComp).isNotNull();
        assertThat(resolvedComp.getScope()).isEqualTo("COMPANY");
        assertThat(resolvedComp.getRetentionDays()).isEqualTo(3650);
    }

    @Test
    @DisplayName("Retention Hold - Applied by Authorized Staff Prevents Expiry Deletion")
    void retentionHold_applied_preventsExpiry() {
        String attachmentId = "ATT-HOLD-1";
        SupportAttachmentDto att = SupportAttachmentDto.builder()
                .attachmentId(attachmentId)
                .ticketReference("HIRR-999")
                .originalFilename("audit.pdf")
                .sanitizedFilename("audit.pdf")
                .sha256Checksum(expectedSha256)
                .retentionDeadline(Instant.now().minus(10, ChronoUnit.DAYS)) // already expired
                .retentionHold(false)
                .status("AVAILABLE")
                .scanStatus("VERIFIED")
                .integrityStatus("VERIFIED")
                .build();

        service.registerAttachment(att);

        // Apply retention hold as SUPPORT_SUPERVISOR
        AttachmentRetentionDetailsResponse holdRes = service.applyRetentionHold(
                attachmentId,
                ApplyRetentionHoldRequest.builder().reason("Pending compliance subpoena inquiry").build(),
                100L,
                "supervisor@hyrrapp.com",
                "Support Supervisor",
                "SUPPORT_SUPERVISOR",
                null
        );

        assertThat(holdRes.isRetentionHold()).isTrue();
        assertThat(holdRes.getRetentionHoldReason()).contains("subpoena");

        // Run expiry evaluation - held file must NOT be deleted
        RetentionEvaluationBatchResult batch = service.evaluateAndProcessRetentionExpiry(10, null);
        assertThat(batch.getHoldProtectedCount()).isGreaterThanOrEqualTo(1);
        assertThat(att.getStatus()).isEqualTo("AVAILABLE"); // still active!

        // Release hold as SUPPORT_SUPERVISOR
        AttachmentRetentionDetailsResponse releaseRes = service.removeRetentionHold(
                attachmentId,
                "Subpoena inquiry resolved",
                100L,
                "supervisor@hyrrapp.com",
                "Support Supervisor",
                "SUPPORT_SUPERVISOR",
                null
        );
        assertThat(releaseRes.isRetentionHold()).isFalse();
    }

    @Test
    @DisplayName("Retention Expiry Evaluation - Quarantined or Tampered Files Preserved for Investigation")
    void expiryEvaluation_tamperedOrQuarantinedFilesPreserved() {
        String attachmentId = "ATT-QUAR-1";
        SupportAttachmentDto att = SupportAttachmentDto.builder()
                .attachmentId(attachmentId)
                .ticketReference("HIRR-888")
                .originalFilename("infected.docx")
                .sanitizedFilename("infected.docx")
                .retentionDeadline(Instant.now().minus(5, ChronoUnit.DAYS))
                .status("QUARANTINED")
                .scanStatus("QUARANTINED")
                .build();

        service.registerAttachment(att);

        RetentionEvaluationBatchResult batch = service.evaluateAndProcessRetentionExpiry(10, null);
        assertThat(batch.getQuarantinedPreservedCount() + batch.getHoldProtectedCount()).isGreaterThanOrEqualTo(1);
        // Storage delete must not be called
        verify(storageService, never()).deleteAttachment(anyString());
    }
}
