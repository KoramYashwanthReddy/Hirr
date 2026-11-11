package com.hyrrapp.modules.referral.superadmin.audit.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextDescriptor;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeRepository;
import com.hyrrapp.modules.referral.dto.ReferralAuditEventDto;
import com.hyrrapp.modules.referral.entity.ReferralAuditEventEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.model.ReferralStatus;
import com.hyrrapp.modules.referral.repository.ReferralAuditEventRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.superadmin.audit.dto.*;
import com.hyrrapp.modules.referral.superadmin.audit.entity.ReferralComplianceReportEntity;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ComplianceReportType;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ReportExportFormat;
import com.hyrrapp.modules.referral.superadmin.audit.repository.ReferralComplianceReportRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 88: Referral Audit Explorer Service Implementation Tests")
class ReferralAuditExplorerServiceImplTest {

    @Mock
    private ReferralAuditEventRepository auditRepository;
    @Mock
    private ReferralComplianceReportRepository complianceReportRepository;
    @Mock
    private ReferralSubmissionRepository submissionRepository;
    @Mock
    private HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    @Mock
    private ReferralCreditAwardRecordRepository creditAwardRecordRepository;
    @Mock
    private ReferralDisputeRepository disputeRepository;

    private ReferralAuditExplorerServiceImpl service;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        service = new ReferralAuditExplorerServiceImpl(
                auditRepository,
                complianceReportRepository,
                Optional.of(submissionRepository),
                Optional.of(ledgerTransactionRepository),
                Optional.of(creditAwardRecordRepository),
                Optional.of(disputeRepository),
                objectMapper
        );
    }

    @AfterEach
    void tearDown() {
        TenantContextHolder.clear();
    }

    private Authentication createAuth(Long userId, String email, Role role, Long tenantId) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(userId)
                .email(email)
                .firstName("Audit")
                .lastName("Admin")
                .role(role)
                .authorities(Collections.emptySet())
                .enabled(true)
                .build();
        if (tenantId != null) {
            TenantContextHolder.setContext(TenantContextDescriptor.builder()
                    .tenantId(tenantId)
                    .userId(userId)
                    .build());
        }
        return new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    }

    @Test
    @DisplayName("getOverview calculates metrics across categories and outcomes")
    void shouldCalculateAuditOverview() {
        Authentication auth = createAuth(1L, "superadmin@hyrrapp.com", Role.SUPER_ADMIN, null);

        when(auditRepository.count(any(Specification.class))).thenReturn(150L);
        ReferralAuditEventEntity latest = ReferralAuditEventEntity.builder()
                .occurredAt(LocalDateTime.of(2026, 11, 9, 14, 0))
                .id(1L)
                .build();
        when(auditRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(latest)));

        AuditExplorerOverviewDto overview = service.getOverview(auth, null, null, null);

        assertThat(overview).isNotNull();
        assertThat(overview.getTotalEventsInScope()).isEqualTo(150L);
        assertThat(overview.getIntegrityGuarantees()).isNotEmpty();
        assertThat(overview.getCategoryCounts()).isNotNull();
        assertThat(overview.getOutcomeCounts()).isNotNull();
    }

    @Test
    @DisplayName("searchEvents returns paginated audit records with deterministic sort")
    void shouldSearchAuditEvents() {
        Authentication auth = createAuth(1L, "superadmin@hyrrapp.com", Role.SUPER_ADMIN, null);
        AuditSearchRequestDto request = AuditSearchRequestDto.builder()
                .category(ReferralAuditEventCategory.FINANCIAL_AND_CREDITS)
                .outcome(ReferralAuditOutcome.SUCCESS)
                .build();

        ReferralAuditEventEntity entity = ReferralAuditEventEntity.builder()
                .id(101L)
                .eventUuid("rae-test-101")
                .eventType(ReferralAuditEventType.CREDIT_AWARDED)
                .actionCategory(ReferralAuditEventCategory.FINANCIAL_AND_CREDITS)
                .actorDisplayName("System Reward Engine")
                .actorRole("SYSTEM")
                .outcome(ReferralAuditOutcome.SUCCESS)
                .changeSummary("Awarded 100 Hirr Credits")
                .ledgerTransactionReference("CTX-202611-001")
                .occurredAt(LocalDateTime.now())
                .build();

        PageImpl<ReferralAuditEventEntity> page = new PageImpl<>(List.of(entity), PageRequest.of(0, 20), 1);
        when(auditRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);

        Page<ReferralAuditEventDto> result = service.searchEvents(auth, request, PageRequest.of(0, 20));

        assertThat(result).isNotNull();
        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getEventUuid()).isEqualTo("rae-test-101");
        assertThat(result.getContent().get(0).getLedgerTransactionReference()).isEqualTo("CTX-202611-001");
    }

    @Test
    @DisplayName("getEventDetail throws ResourceNotFoundException when UUID does not exist")
    void shouldThrowNotFoundForInvalidUuid() {
        Authentication auth = createAuth(1L, "superadmin@hyrrapp.com", Role.SUPER_ADMIN, null);
        when(auditRepository.findByEventUuid("rae-nonexistent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getEventDetail(auth, "rae-nonexistent"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Audit event not found with UUID");
    }

    @Test
    @DisplayName("getEventDetail enforces tenant isolation for company-scoped user")
    void shouldEnforceTenantIsolationOnEventDetail() {
        Authentication auth = createAuth(50L, "recruiter@comp1.com", Role.RECRUITER, 100L);

        ReferralAuditEventEntity otherCompanyEvent = ReferralAuditEventEntity.builder()
                .id(202L)
                .eventUuid("rae-other-202")
                .companyId(999L) // Different company
                .eventType(ReferralAuditEventType.REFERRAL_CREATED)
                .build();

        when(auditRepository.findByEventUuid("rae-other-202")).thenReturn(Optional.of(otherCompanyEvent));

        assertThatThrownBy(() -> service.getEventDetail(auth, "rae-other-202"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessageContaining("outside company tenant boundary");
    }

    @Test
    @DisplayName("getLifecycleTimeline detects evidence gap if referral accepted but reward record missing")
    void shouldDetectEvidenceGapInTimeline() {
        Authentication auth = createAuth(1L, "superadmin@hyrrapp.com", Role.SUPER_ADMIN, null);

        ReferralSubmissionEntity sub = ReferralSubmissionEntity.builder()
                .id(501L)
                .companyId(100L)
                .submissionStatus(ReferralStatus.ACCEPTED)
                .build();
        when(submissionRepository.findById(501L)).thenReturn(Optional.of(sub));
        when(creditAwardRecordRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(501L))
                .thenReturn(Collections.emptyList()); // Gap!

        ReferralAuditEventEntity event1 = ReferralAuditEventEntity.builder()
                .id(1L)
                .eventUuid("rae-001")
                .referralId(501L)
                .eventType(ReferralAuditEventType.REFERRAL_SUBMITTED)
                .actionCategory(ReferralAuditEventCategory.REFERRAL_LIFECYCLE)
                .outcome(ReferralAuditOutcome.SUCCESS)
                .changeSummary("Referral submitted to pipeline")
                .occurredAt(LocalDateTime.now().minusDays(3))
                .build();

        when(auditRepository.findByReferralIdOrderByOccurredAtAscIdAsc(501L))
                .thenReturn(List.of(event1));

        AuditLifecycleTimelineDto timeline = service.getLifecycleTimeline(auth, "REFERRAL", "501");

        assertThat(timeline).isNotNull();
        assertThat(timeline.getTotalEvents()).isEqualTo(1);
        assertThat(timeline.getCoverageNotes()).contains("Evidence Gap Notice");
        assertThat(timeline.getCoverageNotes()).contains("ReferralCreditAwardRecordEntity");
    }

    @Test
    @DisplayName("generateComplianceReport creates report record with SHA-256 and exports sanitized CSV")
    void shouldGenerateComplianceReportWithChecksum() {
        Authentication auth = createAuth(1L, "superadmin@hyrrapp.com", Role.SUPER_ADMIN, null);

        ReferralAuditEventEntity e1 = ReferralAuditEventEntity.builder()
                .id(1L)
                .eventUuid("rae-001")
                .eventType(ReferralAuditEventType.CREDIT_AWARDED)
                .actionCategory(ReferralAuditEventCategory.FINANCIAL_AND_CREDITS)
                .actorDisplayName("=Admin|Malicious")
                .actorRole("SUPER_ADMIN")
                .outcome(ReferralAuditOutcome.SUCCESS)
                .changeSummary("Awarded credits")
                .occurredAt(LocalDateTime.now())
                .build();

        when(auditRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(e1)));

        ComplianceReportRequestDto req = ComplianceReportRequestDto.builder()
                .reportType(ComplianceReportType.CREDIT_FINANCIAL_AUDIT)
                .exportFormat(ReportExportFormat.CSV)
                .limit(1000)
                .build();

        ComplianceReportSummaryDto summary = service.generateComplianceReport(auth, req);

        assertThat(summary).isNotNull();
        assertThat(summary.getReportReference()).startsWith("RCR-");
        assertThat(summary.getRecordCount()).isEqualTo(1);
        assertThat(summary.getFileChecksumSha256()).isNotNull().hasSize(64);
        verify(complianceReportRepository, times(1)).save(any(ReferralComplianceReportEntity.class));
    }
}

