package com.hyrrapp.modules.support.security.operations;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.operations.dto.*;
import com.hyrrapp.modules.support.security.operations.entity.*;
import com.hyrrapp.modules.support.security.operations.repository.*;
import com.hyrrapp.modules.support.security.operations.service.impl.SupportAccessReviewServiceImpl;
import com.hyrrapp.modules.support.security.operations.service.impl.SupportComplianceEvidenceServiceImpl;
import com.hyrrapp.modules.support.security.operations.service.impl.SupportSecurityIncidentServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SupportSecurityOperationsServiceTest {

    @Mock
    private SupportSecurityIncidentRepository incidentRepository;

    @Mock
    private SupportIncidentEventRepository eventRepository;

    @Mock
    private SupportIncidentNoteRepository noteRepository;

    @Mock
    private SupportIncidentActionRepository actionRepository;

    @Mock
    private SupportAccessReviewCampaignRepository campaignRepository;

    @Mock
    private SupportAccessReviewItemRepository reviewItemRepository;

    @Mock
    private SupportComplianceEvidenceRepository evidenceRepository;

    private SupportSecurityIncidentServiceImpl incidentService;
    private SupportAccessReviewServiceImpl accessReviewService;
    private SupportComplianceEvidenceServiceImpl evidenceService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private UserPrincipal adminPrincipal;
    private UserPrincipal auditorPrincipal;

    @BeforeEach
    void setUp() {
        incidentService = new SupportSecurityIncidentServiceImpl(
                incidentRepository,
                eventRepository,
                noteRepository,
                actionRepository,
                objectMapper
        );

        accessReviewService = new SupportAccessReviewServiceImpl(
                campaignRepository,
                reviewItemRepository
        );

        evidenceService = new SupportComplianceEvidenceServiceImpl(
                evidenceRepository
        );

        adminPrincipal = UserPrincipal.builder()
                .id(1L)
                .email("admin@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
                .build();

        auditorPrincipal = UserPrincipal.builder()
                .id(2L)
                .email("auditor@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AUDITOR")))
                .build();

        when(incidentRepository.save(any(SupportSecurityIncidentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void testCreateIncident_SavesWithNewStatusAndTimelineEvent() {
        when(incidentRepository.save(any(SupportSecurityIncidentEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        CreateSecurityIncidentRequest req = CreateSecurityIncidentRequest.builder()
                .title("Unauthorized Admin Token Spike")
                .category("UNAUTHORIZED_ACCESS")
                .severity("HIGH")
                .priority("HIGH")
                .affectedSystems("Support API Gateway")
                .build();

        SecurityIncidentDto dto = incidentService.createIncident(req, adminPrincipal);

        assertNotNull(dto);
        assertEquals("NEW", dto.getStatus());
        assertTrue(dto.getIncidentReference().startsWith("SEC-INC-"));
        assertEquals("HIGH", dto.getSeverity());

        verify(incidentRepository).save(any(SupportSecurityIncidentEntity.class));
        verify(eventRepository).save(argThat(evt ->
                "INCIDENT_CREATED".equals(evt.getEventType()) && "NEW".equals(evt.getNewValue())
        ));
    }

    @Test
    void testTransitionIncident_ValidProgression_Succeeds() {
        SupportSecurityIncidentEntity incident = SupportSecurityIncidentEntity.builder()
                .id(1L)
                .incidentReference("SEC-INC-2026-TEST01")
                .title("Test Incident")
                .category("API_ABUSE")
                .severity("MEDIUM")
                .priority("MEDIUM")
                .status("NEW")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-TEST01")).thenReturn(Optional.of(incident));
        when(incidentRepository.save(any(SupportSecurityIncidentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        // 1. NEW -> INVESTIGATING
        TransitionIncidentStatusRequest req1 = TransitionIncidentStatusRequest.builder()
                .targetStatus("INVESTIGATING")
                .build();
        SecurityIncidentDto res1 = incidentService.transitionStatus("SEC-INC-2026-TEST01", req1, adminPrincipal);
        assertEquals("INVESTIGATING", res1.getStatus());

        // 2. INVESTIGATING -> RESOLVED
        TransitionIncidentStatusRequest req2 = TransitionIncidentStatusRequest.builder()
                .targetStatus("RESOLVED")
                .build();
        SecurityIncidentDto res2 = incidentService.transitionStatus("SEC-INC-2026-TEST01", req2, adminPrincipal);
        assertEquals("RESOLVED", res2.getStatus());

        // 3. RESOLVED -> CLOSED (Requires resolution summary)
        TransitionIncidentStatusRequest req3 = TransitionIncidentStatusRequest.builder()
                .targetStatus("CLOSED")
                .resolutionSummary("Rate limit configured and offending IP blocked")
                .build();
        SecurityIncidentDto res3 = incidentService.transitionStatus("SEC-INC-2026-TEST01", req3, adminPrincipal);
        assertEquals("CLOSED", res3.getStatus());
        assertNotNull(res3.getClosedAt());
    }

    @Test
    void testTransitionIncident_InvalidProgression_ThrowsIllegalStateException() {
        SupportSecurityIncidentEntity incident = SupportSecurityIncidentEntity.builder()
                .id(2L)
                .incidentReference("SEC-INC-2026-TEST02")
                .title("Test Incident")
                .category("SUSPICIOUS_AUTH")
                .status("NEW")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-TEST02")).thenReturn(Optional.of(incident));

        // Direct transition from NEW to CLOSED is strictly prohibited by INV-SEC-OPS-01
        TransitionIncidentStatusRequest invalidReq = TransitionIncidentStatusRequest.builder()
                .targetStatus("CLOSED")
                .resolutionSummary("Bypassing investigation")
                .build();

        assertThrows(IllegalStateException.class, () -> {
            incidentService.transitionStatus("SEC-INC-2026-TEST02", invalidReq, adminPrincipal);
        });
    }

    @Test
    void testTransitionIncident_FalsePositive_RequiresRationale() {
        SupportSecurityIncidentEntity incident = SupportSecurityIncidentEntity.builder()
                .id(3L)
                .incidentReference("SEC-INC-2026-TEST03")
                .title("False Alarm Test")
                .category("CREDENTIAL_EXPOSURE")
                .status("NEW")
                .build();

        when(incidentRepository.findByIncidentReference("SEC-INC-2026-TEST03")).thenReturn(Optional.of(incident));

        // Missing reason when classifying as FALSE_POSITIVE must throw IllegalArgumentException (INV-SEC-OPS-02)
        TransitionIncidentStatusRequest noReasonReq = TransitionIncidentStatusRequest.builder()
                .targetStatus("FALSE_POSITIVE")
                .reason("")
                .build();

        assertThrows(IllegalArgumentException.class, () -> {
            incidentService.transitionStatus("SEC-INC-2026-TEST03", noReasonReq, adminPrincipal);
        });

        // With reason succeeds
        TransitionIncidentStatusRequest validReq = TransitionIncidentStatusRequest.builder()
                .targetStatus("FALSE_POSITIVE")
                .reason("Legitimate penetration testing exercise performed by SecOps")
                .build();

        SecurityIncidentDto res = incidentService.transitionStatus("SEC-INC-2026-TEST03", validReq, adminPrincipal);
        assertEquals("FALSE_POSITIVE", res.getStatus());
        assertEquals("Legitimate penetration testing exercise performed by SecOps", res.getFalsePositiveReason());
    }

    @Test
    void testCreateAccessReviewCampaign_SnapshotsItems() {
        when(campaignRepository.save(any(SupportAccessReviewCampaignEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        CreateReviewCampaignRequest req = CreateReviewCampaignRequest.builder()
                .name("Q1 2026 Global Privileged Review")
                .scopeType("GLOBAL_PRIVILEGED")
                .dueDate(OffsetDateTime.now().plusDays(30))
                .build();

        AccessReviewCampaignDto campaign = accessReviewService.createCampaign(req, adminPrincipal);
        assertNotNull(campaign);
        assertTrue(campaign.getCampaignId().startsWith("ARC-"));
        assertTrue(campaign.getTotalItems() > 0);

        verify(reviewItemRepository).saveAll(anyList());
    }

    @Test
    void testSubmitAccessReviewDecision_SeparationOfDuties_SelfReviewBlocked() {
        SupportAccessReviewItemEntity selfItem = SupportAccessReviewItemEntity.builder()
                .itemId("ARI-SELF-01")
                .campaignId("ARC-TEST-01")
                .subjectIdentifier("admin@hyrrapp.com") // Same as reviewer!
                .subjectDisplayName("Admin User")
                .assignedRole("ROLE_SUPER_ADMIN")
                .decision("PENDING")
                .build();

        when(reviewItemRepository.findByItemId("ARI-SELF-01")).thenReturn(Optional.of(selfItem));

        SubmitReviewDecisionRequest req = SubmitReviewDecisionRequest.builder()
                .decision("APPROVE")
                .build();

        // Reviewer attempting to approve their own access must throw SecurityException (INV-SEC-OPS-03)
        assertThrows(SecurityException.class, () -> {
            accessReviewService.submitDecision("ARI-SELF-01", req, adminPrincipal);
        });
    }

    @Test
    void testSubmitAccessReviewDecision_RevokeRequiresRationale() {
        SupportAccessReviewItemEntity otherItem = SupportAccessReviewItemEntity.builder()
                .itemId("ARI-OTHER-01")
                .campaignId("ARC-TEST-01")
                .subjectIdentifier("other.agent@hyrrapp.com")
                .subjectDisplayName("Other Agent")
                .assignedRole("ROLE_SUPPORT_ADMIN")
                .decision("PENDING")
                .build();

        when(reviewItemRepository.findByItemId("ARI-OTHER-01")).thenReturn(Optional.of(otherItem));
        when(reviewItemRepository.save(any(SupportAccessReviewItemEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        SubmitReviewDecisionRequest noRationaleReq = SubmitReviewDecisionRequest.builder()
                .decision("REVOKE")
                .rationale("") // Blank rationale
                .build();

        assertThrows(IllegalArgumentException.class, () -> {
            accessReviewService.submitDecision("ARI-OTHER-01", noRationaleReq, adminPrincipal);
        });

        SubmitReviewDecisionRequest validReq = SubmitReviewDecisionRequest.builder()
                .decision("REVOKE")
                .rationale("Role no longer required following team transfer")
                .build();

        AccessReviewItemDto decided = accessReviewService.submitDecision("ARI-OTHER-01", validReq, adminPrincipal);
        assertEquals("REVOKE", decided.getDecision());
        assertEquals("EXECUTED", decided.getRemediationStatus());
    }

    @Test
    void testRegisterComplianceEvidence_ComputesSha256Checksum() {
        when(evidenceRepository.save(any(SupportComplianceEvidenceEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        String rawContent = "{\"control\":\"CTRL-AC-01\",\"audit\":\"Passed 100%\"}";
        RegisterEvidenceRequest req = RegisterEvidenceRequest.builder()
                .title("Access Review Audit Log")
                .category("ACCESS_CONTROL")
                .controlId("CTRL-AC-01")
                .sourceType("SYSTEM_GENERATED")
                .rawContentForChecksum(rawContent)
                .build();

        ComplianceEvidenceDto dto = evidenceService.registerEvidence(req, adminPrincipal);
        assertNotNull(dto);
        assertNotNull(dto.getSha256Checksum());
        assertEquals(64, dto.getSha256Checksum().length(), "Must be standard 64-character hex SHA-256 digest");
    }

    @Test
    void testVerifyComplianceEvidence_DetectsChecksumIntegrity() {
        SupportComplianceEvidenceEntity evidence = SupportComplianceEvidenceEntity.builder()
                .evidenceId("EVD-TEST-01")
                .controlId("CTRL-IR-01")
                .sha256Checksum("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
                .verificationStatus("PENDING_REVIEW")
                .build();

        when(evidenceRepository.findByEvidenceId("EVD-TEST-01")).thenReturn(Optional.of(evidence));

        VerifyEvidenceResultDto result = evidenceService.verifyEvidenceIntegrity("EVD-TEST-01", adminPrincipal);
        assertTrue(result.isChecksumMatched());
        assertEquals("VERIFIED", result.getVerificationStatus());
    }

    @Test
    void testExportEvidenceCsv_NeutralizesFormulaInjection() {
        SupportComplianceEvidenceEntity formulaEvidence = SupportComplianceEvidenceEntity.builder()
                .evidenceId("EVD-FORMULA-01")
                .title("=cmd|' /C calc'!A0") // Malicious Excel formula injection payload
                .category("DATA_PROTECTION")
                .controlId("CTRL-DP-01")
                .sourceType("FILE_UPLOAD")
                .sha256Checksum("5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8")
                .verificationStatus("VERIFIED")
                .collectedBy("attacker")
                .collectedAt(OffsetDateTime.now())
                .build();

        when(evidenceRepository.findAll()).thenReturn(List.of(formulaEvidence));

        byte[] csvBytes = evidenceService.exportEvidenceCsv(null, adminPrincipal);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);

        assertTrue(csv.contains("\"'=cmd|' /C calc'!A0\""),
                "OWASP formula injection must prepend single quote (') to cells starting with '='");
    }

    @Test
    void testAuditorZeroMutationGuard_BlocksIncidentAndReviewMutations() {
        CreateSecurityIncidentRequest incReq = CreateSecurityIncidentRequest.builder()
                .title("Auditor Incident Attempt")
                .category("UNAUTHORIZED_ACCESS")
                .severity("LOW")
                .priority("LOW")
                .build();

        assertThrows(SecurityException.class, () -> {
            incidentService.createIncident(incReq, auditorPrincipal);
        }, "Auditor must be blocked from filing incidents");

        CreateReviewCampaignRequest campReq = CreateReviewCampaignRequest.builder()
                .name("Auditor Campaign Attempt")
                .scopeType("GLOBAL_PRIVILEGED")
                .dueDate(OffsetDateTime.now().plusDays(10))
                .build();

        assertThrows(SecurityException.class, () -> {
            accessReviewService.createCampaign(campReq, auditorPrincipal);
        }, "Auditor must be blocked from creating access review campaigns");
    }
}

