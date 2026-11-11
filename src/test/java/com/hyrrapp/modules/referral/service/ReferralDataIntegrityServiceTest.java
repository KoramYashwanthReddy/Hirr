package com.hyrrapp.modules.referral.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.dto.*;
import com.hyrrapp.modules.referral.entity.*;
import com.hyrrapp.modules.referral.exception.*;
import com.hyrrapp.modules.referral.model.*;
import com.hyrrapp.modules.referral.repository.*;
import com.hyrrapp.modules.referral.service.impl.ReferralDataIntegrityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 09: Referral Data Integrity, Backward Compatibility & Migration Safety Service Tests")
class ReferralDataIntegrityServiceTest {

    @Mock
    private ReferralSubmissionRepository submissionRepository;

    @Mock
    private ReferralCampaignRepository campaignRepository;

    @Mock
    private ReferralRewardEligibilityRepository rewardEligibilityRepository;

    @Mock
    private ReferralLinkRepository linkRepository;

    @Mock
    private ReferralQuarantineRecordRepository quarantineRepository;

    @Mock
    private ReferralAuthorizationService authorizationService;

    @Mock
    private ReferralAuditService auditService;

    private ReferralDataIntegrityServiceImpl dataIntegrityService;

    private Authentication superAdminAuth;
    private Authentication companyAdminAuth;

    @BeforeEach
    void setUp() {
        dataIntegrityService = new ReferralDataIntegrityServiceImpl(
                submissionRepository,
                campaignRepository,
                rewardEligibilityRepository,
                linkRepository,
                quarantineRepository,
                authorizationService
        );
        ReflectionTestUtils.setField(dataIntegrityService, "auditService", auditService);

        UserPrincipal superAdmin = new UserPrincipal(
                1L, "admin@hyrrapp.com", "secret", "Super", "Admin",
                Role.SUPER_ADMIN, true,
                List.of(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"))
        );
        superAdminAuth = new UsernamePasswordAuthenticationToken(superAdmin, null, superAdmin.getAuthorities());

        UserPrincipal companyAdmin = new UserPrincipal(
                10L, "owner@acme.com", "secret", "Acme", "Owner",
                Role.RECRUITER, true,
                List.of(new SimpleGrantedAuthority("ROLE_RECRUITER"))
        );
        companyAdminAuth = new UsernamePasswordAuthenticationToken(companyAdmin, null, companyAdmin.getAuthorities());
    }

    @Test
    @DisplayName("Should return integrity overview with active database constraints, invariants and counts")
    void shouldReturnIntegrityOverview() {
        when(submissionRepository.count()).thenReturn(150L);
        when(campaignRepository.count()).thenReturn(12L);
        when(rewardEligibilityRepository.count()).thenReturn(45L);
        when(linkRepository.count()).thenReturn(80L);
        when(quarantineRepository.count()).thenReturn(3L);
        when(quarantineRepository.countByRemediationStatus(ReferralRemediationStatus.UNRESOLVED)).thenReturn(2L);
        when(quarantineRepository.countByRemediationStatus(ReferralRemediationStatus.REMEDIATED)).thenReturn(1L);

        ReferralIntegrityOverviewDto overview = dataIntegrityService.getIntegrityOverview(superAdminAuth, null);

        assertThat(overview).isNotNull();
        assertThat(overview.getModuleId()).isEqualTo("MOD-09");
        assertThat(overview.getTotalSubmissionsAudited()).isEqualTo(150L);
        assertThat(overview.getActiveDatabaseConstraints()).isNotEmpty();
        assertThat(overview.getTemporalInvariants()).isNotEmpty();
        assertThat(overview.getBusinessUniquenessRules()).isNotEmpty();
        assertThat(overview.getQuarantinedRecordsCount()).isEqualTo(3L);
        assertThat(overview.getUnresolvedQuarantineCount()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Audit sweep: should auto-remediate safe whitespace defects when autoRemediateSafeDefects is true")
    void shouldAutoRemediateWhitespaceDefects() {
        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(101L)
                .companyId(1L)
                .candidateEmail("  Candidate@Acme.COM  ")
                .submittedAt(LocalDateTime.now())
                .build();

        when(submissionRepository.findAll()).thenReturn(List.of(sub));

        ReferralIntegrityAuditResultDto result = dataIntegrityService.runIntegrityAuditSweep(superAdminAuth, null, true);

        assertThat(result.isValid()).isTrue();
        assertThat(result.getTotalRecordsAudited()).isEqualTo(1);
        assertThat(result.getAutoRemediatedCount()).isEqualTo(1);
        assertThat(result.getQuarantinedCount()).isEqualTo(0);
        assertThat(sub.getCandidateEmail()).isEqualTo("candidate@acme.com");
        verify(submissionRepository).save(sub);
    }

    @Test
    @DisplayName("Audit sweep: should quarantine impossible temporal sequence (reviewed_at < submitted_at)")
    void shouldQuarantineTemporalSequenceDefects() {
        LocalDateTime submittedAt = LocalDateTime.of(2026, 11, 7, 10, 0);
        LocalDateTime impossibleReviewedAt = LocalDateTime.of(2026, 11, 7, 9, 0); // 1 hour prior

        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(102L)
                .companyId(1L)
                .candidateEmail("valid@candidate.com")
                .submittedAt(submittedAt)
                .reviewedAt(impossibleReviewedAt)
                .build();

        when(submissionRepository.findAll()).thenReturn(List.of(sub));

        ReferralIntegrityAuditResultDto result = dataIntegrityService.runIntegrityAuditSweep(superAdminAuth, null, false);

        assertThat(result.isValid()).isFalse();
        assertThat(result.getViolationsFound()).isEqualTo(1);
        assertThat(result.getQuarantinedCount()).isEqualTo(1);
        assertThat(result.getIssuesFound().getFirst()).contains("reviewed_at precedes submitted_at");
        verify(quarantineRepository).save(any(ReferralQuarantineRecordEntity.class));
    }

    @Test
    @DisplayName("validateSubmissionIntegrity: should block self-referral attempts immediately (REF-DOM-010)")
    void shouldBlockSelfReferralSubmission() {
        ReferralDomainException ex = assertThrows(ReferralDomainException.class, () ->
                dataIntegrityService.validateSubmissionIntegrity(
                        101L, 5L, 20L, 20L, "self@candidate.com", 88L, null
                )
        );
        assertThat(ex.getRuleId()).isEqualTo("REF-DOM-010");
        assertThat(ex.getErrorCode()).isEqualTo("SELF_REFERRAL_PROHIBITED");
    }

    @Test
    @DisplayName("validateSubmissionIntegrity: should block cross-tenant campaign referencing")
    void shouldBlockCrossTenantCampaignReference() {
        ReferralCampaignEntity otherCompanyCampaign = ReferralCampaignEntity.builder()
                .id(5L)
                .companyId(999L) // belongs to company 999, not 101
                .build();

        when(campaignRepository.findById(5L)).thenReturn(Optional.of(otherCompanyCampaign));

        ReferralDomainException ex = assertThrows(ReferralDomainException.class, () ->
                dataIntegrityService.validateSubmissionIntegrity(
                        101L, 5L, 20L, 55L, "candidate@acme.com", 88L, null
                )
        );
        assertThat(ex.getRuleId()).isEqualTo("REF-TENANT-002");
    }

    @Test
    @DisplayName("validateSubmissionIntegrity: should reject duplicate concurrent active submission (REF-INT-001)")
    void shouldRejectDuplicateActiveReferral() {
        ReferralCampaignEntity campaign = ReferralCampaignEntity.builder()
                .id(5L)
                .companyId(101L)
                .build();
        when(campaignRepository.findById(5L)).thenReturn(Optional.of(campaign));

        ReferralSubmissionEntity existingActive = ReferralSubmissionEntity.builder()
                .id(777L)
                .companyId(101L)
                .candidateEmail("existing@candidate.com")
                .jobId(88L)
                .submissionStatus(ReferralStatus.SUBMITTED)
                .build();

        when(submissionRepository.findByCompanyIdAndCandidateEmailAndJobId(101L, "existing@candidate.com", 88L))
                .thenReturn(Optional.of(existingActive));

        ReferralConflictException ex = assertThrows(ReferralConflictException.class, () ->
                dataIntegrityService.validateSubmissionIntegrity(
                        101L, 5L, 20L, 55L, "existing@candidate.com", 88L, null
                )
        );
        assertThat(ex.getRuleId()).isEqualTo("REF-INT-001");
        assertThat(ex.getErrorCode()).isEqualTo("DUPLICATE_CANDIDATE_REFERRAL");
    }

    @Test
    @DisplayName("remediateQuarantinedRecord: should update quarantine record status and record Module 07 audit event")
    void shouldRemediateQuarantinedRecord() {
        ReferralQuarantineRecordEntity entity = ReferralQuarantineRecordEntity.builder()
                .id(1L)
                .quarantineUuid("QRN-TEST-123")
                .companyId(101L)
                .defectCategory(ReferralDefectCategory.DOMAIN_CONSISTENCY)
                .defectDescription("Whitespace in email")
                .remediationStatus(ReferralRemediationStatus.UNRESOLVED)
                .build();

        when(quarantineRepository.findByQuarantineUuid("QRN-TEST-123")).thenReturn(Optional.of(entity));
        when(quarantineRepository.save(any(ReferralQuarantineRecordEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        ReferralQuarantineRemediationRequest req = ReferralQuarantineRemediationRequest.builder()
                .remediationAction("MANUAL_REPAIRED")
                .remediationNotes("Normalized email manually via verified candidate consent")
                .build();

        ReferralQuarantineRecordDto remediated = dataIntegrityService.remediateQuarantinedRecord(
                superAdminAuth, "QRN-TEST-123", req
        );

        assertThat(remediated.getRemediationStatus()).isEqualTo("REMEDIATED");
        assertThat(remediated.getRemediationAction()).isEqualTo("MANUAL_REPAIRED");
        verify(auditService).recordEvent(
                eq(superAdminAuth),
                eq(ReferralAuditEventType.REFERRAL_ADMIN_CORRECTED),
                eq("REFERRAL_QUARANTINE"),
                eq(1L),
                isNull(),
                isNull(),
                eq(101L),
                eq(ReferralAuditOutcome.SUCCESS),
                contains("Remediated quarantined referral record QRN-TEST-123"),
                anyMap(),
                anyMap(),
                eq("Normalized email manually via verified candidate consent"),
                isNull(),
                eq("DATA_INTEGRITY_ENGINE"),
                anyMap()
        );
    }
}

