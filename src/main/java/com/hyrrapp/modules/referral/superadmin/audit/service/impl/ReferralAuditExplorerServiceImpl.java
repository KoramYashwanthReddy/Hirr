package com.hyrrapp.modules.referral.superadmin.audit.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.common.tenant.TenantContextHolder;
import com.hyrrapp.config.CorrelationContext;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeEntity;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeRepository;
import com.hyrrapp.modules.referral.dto.ReferralAuditEventDto;
import com.hyrrapp.modules.referral.entity.ReferralAuditEventEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.model.ReferralAuditEventCategory;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.model.ReferralAuditOutcome;
import com.hyrrapp.modules.referral.repository.ReferralAuditEventRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.superadmin.audit.dto.*;
import com.hyrrapp.modules.referral.superadmin.audit.entity.ReferralComplianceReportEntity;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ComplianceReportType;
import com.hyrrapp.modules.referral.superadmin.audit.enums.ReportExportFormat;
import com.hyrrapp.modules.referral.superadmin.audit.repository.ReferralComplianceReportRepository;
import com.hyrrapp.modules.referral.superadmin.audit.service.ReferralAuditExplorerService;
import com.hyrrapp.modules.referral.superadmin.audit.util.CsvComplianceExportUtil;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralAuditExplorerServiceImpl implements ReferralAuditExplorerService {

    private static final List<String> AUDIT_INTEGRITY_GUARANTEES = List.of(
            "1. Append-Only Immutability: PostgreSQL trigger trg_ref_audit_events_immutable and JPA @PreUpdate/@PreRemove lifecycle guards strictly prevent modifying or deleting audit records.",
            "2. Cryptographic Export Evidence: Compliance reports include SHA-256 checksums and immutable generation metadata in referral_compliance_reports.",
            "3. Spreadsheet Injection Protection: CSV exports sanitize cells starting with '=', '+', '-', '@', tab, or carriage return per RFC 4180 / OWASP CWE-1236.",
            "4. Strict Tenant Isolation: Non-platform users are constrained to their authenticated company tenant boundary; cross-tenant queries are blocked server-side.",
            "5. Authoritative Ledger Precedence: Financial movements reference immutable Hirr Credit ledger entries (CTX-...); audit events describe movements but do not replace the ledger.",
            "6. Non-Recursive Audit Accountability: Administrative access and export events are captured without triggering recursive audit loops."
    );

    private final ReferralAuditEventRepository auditRepository;
    private final ReferralComplianceReportRepository complianceReportRepository;
    private final Optional<ReferralSubmissionRepository> submissionRepository;
    private final Optional<HirrCreditLedgerTransactionRepository> ledgerTransactionRepository;
    private final Optional<ReferralCreditAwardRecordRepository> creditAwardRecordRepository;
    private final Optional<ReferralDisputeRepository> disputeRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public AuditExplorerOverviewDto getOverview(Authentication authentication, Long companyId, LocalDateTime fromDate, LocalDateTime toDate) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveEffectiveCompanyId(principal, companyId);

        Specification<ReferralAuditEventEntity> baseSpec = buildBaseSpec(effectiveCompanyId, fromDate, toDate);

        long totalEvents = auditRepository.count(baseSpec);

        // Count privileged actions
        Specification<ReferralAuditEventEntity> privSpec = baseSpec.and((root, query, cb) ->
                root.get("actionCategory").in(ReferralAuditEventCategory.ADMINISTRATIVE_ACTION, ReferralAuditEventCategory.GOVERNANCE_AND_CONTROL)
        );
        long totalPrivileged = auditRepository.count(privSpec);

        // Count security denied
        Specification<ReferralAuditEventEntity> deniedSpec = baseSpec.and((root, query, cb) ->
                cb.or(
                        cb.equal(root.get("outcome"), ReferralAuditOutcome.DENIED),
                        cb.equal(root.get("actionCategory"), ReferralAuditEventCategory.SECURITY_AND_ACCESS)
                )
        );
        long totalDenied = auditRepository.count(deniedSpec);

        // Count financial
        Specification<ReferralAuditEventEntity> finSpec = baseSpec.and((root, query, cb) ->
                cb.equal(root.get("actionCategory"), ReferralAuditEventCategory.FINANCIAL_AND_CREDITS)
        );
        long totalFinancial = auditRepository.count(finSpec);

        // Count disputes
        Specification<ReferralAuditEventEntity> disputeSpec = baseSpec.and((root, query, cb) ->
                cb.like(root.get("eventType").as(String.class), "DISPUTE_%")
        );
        long totalDisputes = auditRepository.count(disputeSpec);

        // Category counts
        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        for (ReferralAuditEventCategory cat : ReferralAuditEventCategory.values()) {
            Specification<ReferralAuditEventEntity> catSpec = baseSpec.and((root, query, cb) ->
                    cb.equal(root.get("actionCategory"), cat)
            );
            categoryCounts.put(cat.name(), auditRepository.count(catSpec));
        }

        // Outcome counts
        Map<String, Long> outcomeCounts = new LinkedHashMap<>();
        for (ReferralAuditOutcome out : ReferralAuditOutcome.values()) {
            Specification<ReferralAuditEventEntity> outSpec = baseSpec.and((root, query, cb) ->
                    cb.equal(root.get("outcome"), out)
            );
            outcomeCounts.put(out.name(), auditRepository.count(outSpec));
        }

        // Find latest event timestamp
        Page<ReferralAuditEventEntity> latestPage = auditRepository.findAll(baseSpec, PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "occurredAt", "id")));
        LocalDateTime latestTimestamp = latestPage.hasContent() ? latestPage.getContent().get(0).getOccurredAt() : null;

        return AuditExplorerOverviewDto.builder()
                .totalEventsInScope(totalEvents)
                .totalPrivilegedActions(totalPrivileged)
                .totalSecurityDeniedEvents(totalDenied)
                .totalFinancialEvents(totalFinancial)
                .totalDisputeEvents(totalDisputes)
                .totalDistinctActors(0L) // Derived dynamically if needed
                .latestEventTimestamp(latestTimestamp)
                .categoryCounts(categoryCounts)
                .outcomeCounts(outcomeCounts)
                .integrityGuarantees(AUDIT_INTEGRITY_GUARANTEES)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralAuditEventDto> searchEvents(Authentication authentication, AuditSearchRequestDto searchRequest, Pageable pageable) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveEffectiveCompanyId(principal, searchRequest.getCompanyId());

        Specification<ReferralAuditEventEntity> spec = buildSearchSpecification(searchRequest, effectiveCompanyId);

        Pageable sortedPageable = ensureDeterministicSort(pageable);
        Page<ReferralAuditEventEntity> page = auditRepository.findAll(spec, sortedPageable);

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        return page.map(e -> toDto(e, !isPlatformAdmin));
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralAuditEventDto getEventDetail(Authentication authentication, String eventUuid) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);

        ReferralAuditEventEntity entity = auditRepository.findByEventUuid(eventUuid)
                .orElseThrow(() -> new ResourceNotFoundException("Audit event not found with UUID: " + eventUuid));

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        if (!isPlatformAdmin) {
            Long userTenantId = TenantContextHolder.getTenantId();
            if (entity.getCompanyId() != null && !entity.getCompanyId().equals(userTenantId)) {
                throw new UnauthorizedException("Unauthorized access to audit event outside company tenant boundary");
            }
        }

        return toDto(entity, !isPlatformAdmin);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLifecycleTimelineDto getLifecycleTimeline(Authentication authentication, String targetType, String targetReference) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = isPlatformAdmin(principal);
        Long userTenantId = TenantContextHolder.getTenantId();

        String normalizedType = targetType.trim().toUpperCase();
        List<ReferralAuditEventEntity> events = new ArrayList<>();
        Long targetCompanyId = null;
        String lifecycleStatus = "UNKNOWN";
        List<String> coverageNotesList = new ArrayList<>();

        if ("REFERRAL".equals(normalizedType)) {
            Long referralId = parseLongOrThrow(targetReference, "Referral ID");
            events = auditRepository.findByReferralIdOrderByOccurredAtAscIdAsc(referralId);

            if (submissionRepository.isPresent()) {
                Optional<ReferralSubmissionEntity> subOpt = submissionRepository.get().findById(referralId);
                if (subOpt.isPresent()) {
                    ReferralSubmissionEntity sub = subOpt.get();
                    targetCompanyId = sub.getCompanyId();
                    lifecycleStatus = sub.getSubmissionStatus() != null ? sub.getSubmissionStatus().name() : "RECORDED";
                } else {
                    coverageNotesList.add("Notice: Referral submission #" + referralId + " was not located in authoritative active submissions.");
                }
            }

            if (creditAwardRecordRepository.isPresent()) {
                List<ReferralCreditAwardRecordEntity> awards = creditAwardRecordRepository.get().findByReferralSubmissionIdOrderByCreatedAtDesc(referralId);
                if (awards.isEmpty() && "ACCEPTED".equalsIgnoreCase(lifecycleStatus)) {
                    coverageNotesList.add("Evidence Gap Notice: Referral marked ACCEPTED but no matching ReferralCreditAwardRecordEntity found.");
                }
            }
        } else if ("LEDGER_TRANSACTION".equals(normalizedType)) {
            events = auditRepository.findByLedgerTransactionReferenceOrderByOccurredAtAscIdAsc(targetReference);
            if (ledgerTransactionRepository.isPresent()) {
                Optional<HirrCreditLedgerTransactionEntity> txOpt = ledgerTransactionRepository.get().findByTransactionReference(targetReference);
                if (txOpt.isPresent()) {
                    lifecycleStatus = "CONFIRMED_LEDGER_TRANSACTION";
                } else {
                    coverageNotesList.add("Notice: Ledger transaction reference '" + targetReference + "' not found in authoritative immutable ledger table.");
                }
            }
        } else if ("REWARD".equals(normalizedType)) {
            Long rewardId = parseLongOrThrow(targetReference, "Reward ID");
            events = auditRepository.findByRewardIdOrderByOccurredAtAscIdAsc(rewardId);
            if (creditAwardRecordRepository.isPresent()) {
                Optional<ReferralCreditAwardRecordEntity> awardOpt = creditAwardRecordRepository.get().findById(rewardId);
                if (awardOpt.isPresent()) {
                    ReferralCreditAwardRecordEntity award = awardOpt.get();
                    targetCompanyId = award.getCompanyId();
                    lifecycleStatus = award.getLifecycleState() != null ? award.getLifecycleState().name() : "RECORDED";
                }
            }
        } else if ("DISPUTE".equals(normalizedType)) {
            Long disputeId = parseLongOrThrow(targetReference, "Dispute ID");
            events = auditRepository.findByDisputeIdOrderByOccurredAtAscIdAsc(disputeId);
            if (disputeRepository.isPresent()) {
                Optional<ReferralDisputeEntity> dispOpt = disputeRepository.get().findById(disputeId);
                if (dispOpt.isPresent()) {
                    ReferralDisputeEntity disp = dispOpt.get();
                    targetCompanyId = disp.getCompanyId();
                    lifecycleStatus = disp.getStatus() != null ? disp.getStatus().name() : "RECORDED";
                }
            }
        } else {
            throw new IllegalArgumentException("Unsupported target type: " + targetType + ". Must be REFERRAL, LEDGER_TRANSACTION, REWARD, or DISPUTE.");
        }

        // Tenant verification
        if (!isPlatformAdmin && targetCompanyId != null && !targetCompanyId.equals(userTenantId)) {
            throw new UnauthorizedException("Unauthorized access to timeline outside authorized company tenant boundary");
        }

        List<AuditTimelineItemDto> timelineItems = new ArrayList<>();
        int seq = 1;
        for (ReferralAuditEventEntity e : events) {
            timelineItems.add(AuditTimelineItemDto.builder()
                    .sequenceNumber(seq++)
                    .eventUuid(e.getEventUuid())
                    .eventType(e.getEventType() != null ? e.getEventType().name() : null)
                    .displayName(e.getEventType() != null ? e.getEventType().getDisplayName() : null)
                    .actionCategory(e.getActionCategory() != null ? e.getActionCategory().name() : null)
                    .actorDisplayName(!isPlatformAdmin ? "Authorized Reviewer" : e.getActorDisplayName())
                    .actorRole(e.getActorRole())
                    .outcome(e.getOutcome() != null ? e.getOutcome().name() : null)
                    .changeSummary(e.getChangeSummary())
                    .occurredAt(e.getOccurredAt())
                    .correlationId(e.getCorrelationId())
                    .ledgerTransactionReference(e.getLedgerTransactionReference())
                    .authoritative(true)
                    .evidenceGapNotice(null)
                    .build());
        }

        String coverageNotes = coverageNotesList.isEmpty()
                ? "All events chronologically reconstructed from authoritative append-only audit records."
                : String.join(" | ", coverageNotesList);

        return AuditLifecycleTimelineDto.builder()
                .targetType(normalizedType)
                .targetReference(targetReference)
                .companyId(targetCompanyId)
                .totalEvents(timelineItems.size())
                .lifecycleStatus(lifecycleStatus)
                .timelineItems(timelineItems)
                .coverageNotes(coverageNotes)
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PrivilegedAccessEventDto> getPrivilegedAccessHistory(Authentication authentication, AuditSearchRequestDto searchRequest, Pageable pageable) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveEffectiveCompanyId(principal, searchRequest.getCompanyId());

        searchRequest.setPrivilegedActionOnly(true);
        Specification<ReferralAuditEventEntity> spec = buildSearchSpecification(searchRequest, effectiveCompanyId);

        Pageable sortedPageable = ensureDeterministicSort(pageable);
        Page<ReferralAuditEventEntity> page = auditRepository.findAll(spec, sortedPageable);

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        return page.map(e -> PrivilegedAccessEventDto.builder()
                .id(e.getId())
                .eventUuid(e.getEventUuid())
                .actorUserId(!isPlatformAdmin ? null : e.getActorUserId())
                .actorDisplayName(!isPlatformAdmin ? "Authorized Administrator" : e.getActorDisplayName())
                .actorEmailMasked(!isPlatformAdmin ? null : e.getActorEmailMasked())
                .actorRole(e.getActorRole())
                .actionCategory(e.getActionCategory() != null ? e.getActionCategory().name() : null)
                .eventType(e.getEventType() != null ? e.getEventType().name() : null)
                .eventDisplayName(e.getEventType() != null ? e.getEventType().getDisplayName() : null)
                .targetResourceType(e.getResourceType())
                .targetResourceId(e.getResourceId())
                .companyId(e.getCompanyId())
                .outcome(e.getOutcome() != null ? e.getOutcome().name() : null)
                .changeSummary(e.getChangeSummary())
                .adminReason(!isPlatformAdmin ? null : e.getAdminReason())
                .correlationId(e.getCorrelationId())
                .ipAddress(!isPlatformAdmin ? null : e.getIpAddress())
                .occurredAt(e.getOccurredAt())
                .build());
    }

    @Override
    @Transactional
    public ComplianceReportSummaryDto generateComplianceReport(Authentication authentication, ComplianceReportRequestDto request) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        boolean isPlatformAdmin = isPlatformAdmin(principal);
        Long effectiveCompanyId = resolveEffectiveCompanyId(principal, request.getCompanyId());

        // Prepare bounded search spec
        AuditSearchRequestDto filter = AuditSearchRequestDto.builder()
                .fromDate(request.getFromDate())
                .toDate(request.getToDate())
                .category(request.getCategory())
                .companyId(effectiveCompanyId)
                .build();

        // Scope to report type
        Specification<ReferralAuditEventEntity> spec = buildReportTypeSpec(request.getReportType(), filter, effectiveCompanyId);

        int maxLimit = Math.min(Math.max(1, request.getLimit() != null ? request.getLimit() : 5000), 10000);
        Page<ReferralAuditEventEntity> recordPage = auditRepository.findAll(
                spec,
                PageRequest.of(0, maxLimit, Sort.by(Sort.Direction.ASC, "occurredAt", "id"))
        );
        List<ReferralAuditEventEntity> records = recordPage.getContent();

        // Generate payload bytes
        byte[] exportBytes;
        ReportExportFormat format = request.getExportFormat() != null ? request.getExportFormat() : ReportExportFormat.CSV;
        if (format == ReportExportFormat.JSON) {
            exportBytes = generateJsonExport(records, request, principal);
        } else {
            exportBytes = generateCsvExport(records, request, principal);
        }

        String checksumSha256 = CsvComplianceExportUtil.calculateSha256(exportBytes);
        String reportRef = "RCR-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMM")) + "-" + generateRandomSuffix(6);

        String disclaimer = "Authoritative compliance report generated from immutable referral audit records. " +
                "Financial records remain bounded by the double-entry Hirr Credits ledger. " +
                "Total records: " + records.size() + ". Applied filters: " + (request.getNotes() != null ? request.getNotes() : "None");

        ReferralComplianceReportEntity reportEntity = ReferralComplianceReportEntity.builder()
                .reportReference(reportRef)
                .reportType(request.getReportType())
                .exportFormat(format)
                .requestingUserId(principal.getId())
                .requestingUserEmail(principal.getEmail() != null ? principal.getEmail() : "admin@hyrrapp.com")
                .companyId(effectiveCompanyId)
                .filtersAppliedJson(serializeSafeJson(filter))
                .recordCount(records.size())
                .fileChecksumSha256(checksumSha256)
                .status("COMPLETED")
                .disclaimerNotes(disclaimer)
                .generatedAt(LocalDateTime.now())
                .build();

        complianceReportRepository.save(reportEntity);

        // Non-recursively record audit event of report generation
        recordExportAuditEvent(principal, reportRef, request.getReportType().name(), records.size(), effectiveCompanyId);

        log.info("Generated compliance report ref={}, type={}, records={}, sha256={}",
                reportRef, request.getReportType(), records.size(), checksumSha256);

        return ComplianceReportSummaryDto.builder()
                .reportReference(reportRef)
                .reportType(request.getReportType())
                .reportDisplayName(request.getReportType().getDisplayName())
                .exportFormat(format)
                .requestingUserId(principal.getId())
                .requestingUserEmail(principal.getEmail())
                .companyId(effectiveCompanyId)
                .recordCount(records.size())
                .fileChecksumSha256(checksumSha256)
                .status("COMPLETED")
                .disclaimerNotes(disclaimer)
                .generatedAt(reportEntity.getGeneratedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportReportData(Authentication authentication, String reportReference) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        ReferralComplianceReportEntity report = complianceReportRepository.findByReportReference(reportReference)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance report not found: " + reportReference));

        boolean isPlatformAdmin = isPlatformAdmin(principal);
        if (!isPlatformAdmin) {
            Long userTenantId = TenantContextHolder.getTenantId();
            if (report.getCompanyId() != null && !report.getCompanyId().equals(userTenantId)) {
                throw new UnauthorizedException("Unauthorized access to compliance report outside company tenant boundary");
            }
        }

        // Re-generate or return formatted export
        ComplianceReportRequestDto req = ComplianceReportRequestDto.builder()
                .reportType(report.getReportType())
                .exportFormat(report.getExportFormat())
                .companyId(report.getCompanyId())
                .limit(report.getRecordCount() > 0 ? report.getRecordCount() : 5000)
                .build();

        AuditSearchRequestDto filter = AuditSearchRequestDto.builder()
                .companyId(report.getCompanyId())
                .build();
        Specification<ReferralAuditEventEntity> spec = buildReportTypeSpec(report.getReportType(), filter, report.getCompanyId());
        List<ReferralAuditEventEntity> records = auditRepository.findAll(
                spec,
                PageRequest.of(0, req.getLimit(), Sort.by(Sort.Direction.ASC, "occurredAt", "id"))
        ).getContent();

        if (report.getExportFormat() == ReportExportFormat.JSON) {
            return generateJsonExport(records, req, principal);
        }
        return generateCsvExport(records, req, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ComplianceReportSummaryDto> getReportHistory(Authentication authentication, Long companyId, Pageable pageable) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        Long effectiveCompanyId = resolveEffectiveCompanyId(principal, companyId);

        Page<ReferralComplianceReportEntity> page;
        if (effectiveCompanyId != null) {
            page = complianceReportRepository.findByCompanyIdOrderByCreatedAtDesc(effectiveCompanyId, pageable);
        } else {
            page = complianceReportRepository.findAllByOrderByCreatedAtDesc(pageable);
        }

        return page.map(r -> ComplianceReportSummaryDto.builder()
                .reportReference(r.getReportReference())
                .reportType(r.getReportType())
                .reportDisplayName(r.getReportType().getDisplayName())
                .exportFormat(r.getExportFormat())
                .requestingUserId(r.getRequestingUserId())
                .requestingUserEmail(r.getRequestingUserEmail())
                .companyId(r.getCompanyId())
                .recordCount(r.getRecordCount())
                .fileChecksumSha256(r.getFileChecksumSha256())
                .status(r.getStatus())
                .disclaimerNotes(r.getDisclaimerNotes())
                .generatedAt(r.getGeneratedAt())
                .build());
    }

    @Override
    @Transactional
    public void recordPrivilegedAccess(
            Authentication authentication,
            ReferralAuditEventType eventType,
            String resourceType,
            Long resourceId,
            Long referralId,
            Long companyId,
            String reason,
            String details
    ) {
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        String correlationId = CorrelationContext.sanitizeOrGenerate(CorrelationContext.getCorrelationId());

        ReferralAuditEventEntity audit = ReferralAuditEventEntity.builder()
                .eventUuid("rae-" + UUID.randomUUID())
                .eventType(eventType)
                .actionCategory(eventType.getCategory())
                .resourceType(resourceType)
                .resourceId(resourceId)
                .referralId(referralId)
                .companyId(companyId)
                .actorUserId(principal.getId())
                .actorDisplayName(resolvePrincipalName(principal))
                .actorEmailMasked(maskEmail(principal.getEmail()))
                .actorRole(principal.getRole() != null ? principal.getRole().name() : "ADMIN")
                .outcome(ReferralAuditOutcome.SUCCESS)
                .changeSummary(details != null ? details : "Privileged action recorded: " + eventType.getDisplayName())
                .adminReason(reason)
                .correlationId(correlationId)
                .sourceChannel("WEB_API")
                .occurredAt(LocalDateTime.now())
                .build();

        auditRepository.save(audit);
    }

    // =========================================================================
    // Internal Specifications & Exporters
    // =========================================================================

    private Specification<ReferralAuditEventEntity> buildBaseSpec(Long companyId, LocalDateTime from, LocalDateTime to) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (companyId != null) {
                predicates.add(cb.equal(root.get("companyId"), companyId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), to));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Specification<ReferralAuditEventEntity> buildSearchSpecification(AuditSearchRequestDto filter, Long companyId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (companyId != null) {
                predicates.add(cb.equal(root.get("companyId"), companyId));
            }
            if (filter.getFromDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), filter.getFromDate()));
            }
            if (filter.getToDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("occurredAt"), filter.getToDate()));
            }
            if (filter.getCategory() != null) {
                predicates.add(cb.equal(root.get("actionCategory"), filter.getCategory()));
            }
            if (filter.getEventType() != null) {
                predicates.add(cb.equal(root.get("eventType"), filter.getEventType()));
            }
            if (filter.getActorUserId() != null) {
                predicates.add(cb.equal(root.get("actorUserId"), filter.getActorUserId()));
            }
            if (filter.getActorQuery() != null && !filter.getActorQuery().isBlank()) {
                String pattern = "%" + filter.getActorQuery().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("actorDisplayName")), pattern),
                        cb.like(cb.lower(root.get("actorEmailMasked")), pattern)
                ));
            }
            if (filter.getReferralId() != null) {
                predicates.add(cb.equal(root.get("referralId"), filter.getReferralId()));
            }
            if (filter.getRewardId() != null) {
                predicates.add(cb.equal(root.get("rewardId"), filter.getRewardId()));
            }
            if (filter.getLedgerTransactionReference() != null && !filter.getLedgerTransactionReference().isBlank()) {
                predicates.add(cb.equal(root.get("ledgerTransactionReference"), filter.getLedgerTransactionReference().trim()));
            }
            if (filter.getDisputeId() != null) {
                predicates.add(cb.equal(root.get("disputeId"), filter.getDisputeId()));
            }
            if (filter.getCorrelationId() != null && !filter.getCorrelationId().isBlank()) {
                predicates.add(cb.equal(root.get("correlationId"), filter.getCorrelationId().trim()));
            }
            if (filter.getOutcome() != null) {
                predicates.add(cb.equal(root.get("outcome"), filter.getOutcome()));
            }
            if (Boolean.TRUE.equals(filter.getPrivilegedActionOnly())) {
                predicates.add(root.get("actionCategory").in(
                        ReferralAuditEventCategory.ADMINISTRATIVE_ACTION,
                        ReferralAuditEventCategory.GOVERNANCE_AND_CONTROL
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Specification<ReferralAuditEventEntity> buildReportTypeSpec(
            ComplianceReportType reportType,
            AuditSearchRequestDto filter,
            Long companyId
    ) {
        Specification<ReferralAuditEventEntity> spec = buildSearchSpecification(filter, companyId);

        if (reportType == ComplianceReportType.REFERRAL_LIFECYCLE_AUDIT) {
            return spec.and((root, query, cb) -> cb.equal(root.get("actionCategory"), ReferralAuditEventCategory.REFERRAL_LIFECYCLE));
        } else if (reportType == ComplianceReportType.CREDIT_FINANCIAL_AUDIT) {
            return spec.and((root, query, cb) -> cb.equal(root.get("actionCategory"), ReferralAuditEventCategory.FINANCIAL_AND_CREDITS));
        } else if (reportType == ComplianceReportType.PRIVILEGED_ACCESS_AUDIT) {
            return spec.and((root, query, cb) -> root.get("actionCategory").in(
                    ReferralAuditEventCategory.ADMINISTRATIVE_ACTION,
                    ReferralAuditEventCategory.GOVERNANCE_AND_CONTROL
            ));
        } else if (reportType == ComplianceReportType.DISPUTE_ADJUSTMENT_AUDIT) {
            return spec.and((root, query, cb) -> cb.or(
                    cb.like(root.get("eventType").as(String.class), "DISPUTE_%"),
                    cb.equal(root.get("eventType"), ReferralAuditEventType.CREDIT_ADJUSTMENT_EXECUTED)
            ));
        } else if (reportType == ComplianceReportType.POLICY_AND_EMERGENCY_CONTROL_AUDIT) {
            return spec.and((root, query, cb) -> cb.or(
                    cb.equal(root.get("actionCategory"), ReferralAuditEventCategory.CAMPAIGN_AND_POLICY),
                    cb.like(root.get("eventType").as(String.class), "EMERGENCY_%"),
                    cb.like(root.get("eventType").as(String.class), "GLOBAL_POLICY_%")
            ));
        } else if (reportType == ComplianceReportType.RECONCILIATION_EXCEPTION_AUDIT) {
            return spec.and((root, query, cb) -> cb.equal(root.get("eventType"), ReferralAuditEventType.RECONCILIATION_DISCREPANCY_FLAGGED));
        }

        return spec;
    }

    private byte[] generateCsvExport(List<ReferralAuditEventEntity> records, ComplianceReportRequestDto request, UserPrincipal principal) {
        StringBuilder csv = new StringBuilder();

        // Header Comments
        csv.append("# HirrApp Enterprise Referral Compliance Audit Report\r\n");
        csv.append("# Report Type: ").append(request.getReportType().getDisplayName()).append("\r\n");
        csv.append("# Generated At: ").append(LocalDateTime.now()).append("\r\n");
        csv.append("# Requesting Admin: ").append(principal.getEmail()).append("\r\n");
        csv.append("# Record Count: ").append(records.size()).append("\r\n");
        csv.append("#\r\n");

        // Column Headers
        List<String> headers = List.of(
                "Event UUID", "Occurred At", "Category", "Event Type",
                "Outcome", "Actor Display Name", "Actor Role", "Company ID",
                "Referral ID", "Reward ID", "Ledger Reference", "Dispute ID",
                "Change Summary", "Admin Reason", "Correlation ID"
        );
        csv.append(CsvComplianceExportUtil.formatRow(headers));

        // Rows with strict cell sanitization against formula injection
        for (ReferralAuditEventEntity e : records) {
            List<String> row = List.of(
                    e.getEventUuid() != null ? e.getEventUuid() : "",
                    e.getOccurredAt() != null ? e.getOccurredAt().toString() : "",
                    e.getActionCategory() != null ? e.getActionCategory().name() : "",
                    e.getEventType() != null ? e.getEventType().name() : "",
                    e.getOutcome() != null ? e.getOutcome().name() : "",
                    e.getActorDisplayName() != null ? e.getActorDisplayName() : "",
                    e.getActorRole() != null ? e.getActorRole() : "",
                    e.getCompanyId() != null ? e.getCompanyId().toString() : "",
                    e.getReferralId() != null ? e.getReferralId().toString() : "",
                    e.getRewardId() != null ? e.getRewardId().toString() : "",
                    e.getLedgerTransactionReference() != null ? e.getLedgerTransactionReference() : "",
                    e.getDisputeId() != null ? e.getDisputeId().toString() : "",
                    e.getChangeSummary() != null ? e.getChangeSummary() : "",
                    e.getAdminReason() != null ? e.getAdminReason() : "",
                    e.getCorrelationId() != null ? e.getCorrelationId() : ""
            );
            csv.append(CsvComplianceExportUtil.formatRow(row));
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private byte[] generateJsonExport(List<ReferralAuditEventEntity> records, ComplianceReportRequestDto request, UserPrincipal principal) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("reportTitle", request.getReportType().getDisplayName());
        root.put("reportType", request.getReportType().name());
        root.put("generatedAt", LocalDateTime.now().toString());
        root.put("requestingAdmin", principal.getEmail());
        root.put("recordCount", records.size());

        List<Map<String, Object>> items = new ArrayList<>();
        for (ReferralAuditEventEntity e : records) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("eventUuid", e.getEventUuid());
            item.put("occurredAt", e.getOccurredAt() != null ? e.getOccurredAt().toString() : null);
            item.put("category", e.getActionCategory() != null ? e.getActionCategory().name() : null);
            item.put("eventType", e.getEventType() != null ? e.getEventType().name() : null);
            item.put("outcome", e.getOutcome() != null ? e.getOutcome().name() : null);
            item.put("actorDisplayName", e.getActorDisplayName());
            item.put("actorRole", e.getActorRole());
            item.put("companyId", e.getCompanyId());
            item.put("referralId", e.getReferralId());
            item.put("rewardId", e.getRewardId());
            item.put("ledgerTransactionReference", e.getLedgerTransactionReference());
            item.put("disputeId", e.getDisputeId());
            item.put("changeSummary", e.getChangeSummary());
            item.put("adminReason", e.getAdminReason());
            item.put("correlationId", e.getCorrelationId());
            items.add(item);
        }
        root.put("records", items);

        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(root);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize compliance report to JSON", e);
        }
    }

    private void recordExportAuditEvent(UserPrincipal principal, String reportRef, String reportType, int count, Long companyId) {
        try {
            ReferralAuditEventEntity exportAudit = ReferralAuditEventEntity.builder()
                    .eventUuid("rae-" + UUID.randomUUID())
                    .eventType(ReferralAuditEventType.COMPLIANCE_REPORT_EXPORTED)
                    .actionCategory(ReferralAuditEventCategory.GOVERNANCE_AND_CONTROL)
                    .resourceType("COMPLIANCE_REPORT")
                    .actorUserId(principal.getId())
                    .actorDisplayName(resolvePrincipalName(principal))
                    .actorEmailMasked(maskEmail(principal.getEmail()))
                    .actorRole(principal.getRole() != null ? principal.getRole().name() : "ADMIN")
                    .outcome(ReferralAuditOutcome.SUCCESS)
                    .changeSummary("Exported " + reportType + " report [" + reportRef + "] containing " + count + " records")
                    .adminReason("Compliance Audit Export")
                    .correlationId(CorrelationContext.sanitizeOrGenerate(CorrelationContext.getCorrelationId()))
                    .companyId(companyId)
                    .sourceChannel("WEB_API")
                    .occurredAt(LocalDateTime.now())
                    .build();
            auditRepository.save(exportAudit);
        } catch (Exception ex) {
            log.warn("Non-fatal: failed to record export audit event: {}", ex.getMessage());
        }
    }

    private ReferralAuditEventDto toDto(ReferralAuditEventEntity entity, boolean redactInternal) {
        if (entity == null) return null;
        return ReferralAuditEventDto.builder()
                .id(entity.getId())
                .eventUuid(entity.getEventUuid())
                .idempotencyKey(entity.getIdempotencyKey())
                .eventType(entity.getEventType() != null ? entity.getEventType().name() : null)
                .eventDisplayName(entity.getEventType() != null ? entity.getEventType().getDisplayName() : null)
                .actionCategory(entity.getActionCategory() != null ? entity.getActionCategory().name() : null)
                .resourceType(entity.getResourceType())
                .resourceId(entity.getResourceId())
                .referralId(entity.getReferralId())
                .rewardId(entity.getRewardId())
                .ledgerTransactionReference(entity.getLedgerTransactionReference())
                .disputeId(entity.getDisputeId())
                .campaignId(entity.getCampaignId())
                .companyId(entity.getCompanyId())
                .actorUserId(redactInternal ? null : entity.getActorUserId())
                .actorDisplayName(redactInternal ? "Authorized Reviewer" : entity.getActorDisplayName())
                .actorEmailMasked(redactInternal ? null : entity.getActorEmailMasked())
                .actorRole(entity.getActorRole())
                .outcome(entity.getOutcome() != null ? entity.getOutcome().name() : null)
                .changeSummary(entity.getChangeSummary())
                .previousStateSnapshot(entity.getPreviousStateSnapshot())
                .resultingStateSnapshot(entity.getResultingStateSnapshot())
                .adminReason(redactInternal ? null : entity.getAdminReason())
                .correlationId(entity.getCorrelationId())
                .sourceChannel(entity.getSourceChannel())
                .ipAddress(redactInternal ? null : entity.getIpAddress())
                .userAgent(redactInternal ? null : entity.getUserAgent())
                .metadataJson(redactInternal ? null : entity.getMetadataJson())
                .occurredAt(entity.getOccurredAt())
                .build();
    }

    private Pageable ensureDeterministicSort(Pageable pageable) {
        if (pageable.getSort().isSorted()) {
            return pageable;
        }
        return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "occurredAt", "id"));
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication auth) {
        if (auth == null || !auth.isAuthenticated()) {
            throw new UnauthorizedException("Authentication context is required");
        }
        if (auth.getPrincipal() instanceof UserPrincipal p) {
            return p;
        }
        throw new UnauthorizedException("Invalid user principal in security context");
    }

    private boolean isPlatformAdmin(UserPrincipal principal) {
        return principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
    }

    private Long resolveEffectiveCompanyId(UserPrincipal principal, Long requestedCompanyId) {
        if (isPlatformAdmin(principal)) {
            return requestedCompanyId;
        }
        Long userTenantId = TenantContextHolder.getTenantId();
        if (userTenantId == null) {
            throw new UnauthorizedException("Company tenant context is required for company-scoped user");
        }
        if (requestedCompanyId != null && !requestedCompanyId.equals(userTenantId)) {
            throw new UnauthorizedException("Cross-tenant access prohibited");
        }
        return userTenantId;
    }

    private Long parseLongOrThrow(String value, String fieldName) {
        try {
            return Long.parseLong(value.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException(fieldName + " must be a valid numeric identifier: " + value);
        }
    }

    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "u***@***";
        String[] parts = email.split("@");
        String name = parts[0];
        String domain = parts[1];
        String maskedName = name.length() > 2 ? name.substring(0, 2) + "***" : name.charAt(0) + "***";
        return maskedName + "@" + domain;
    }

    private String generateRandomSuffix(int length) {
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(length);
        String chars = "0123456789ABCDEF";
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private String resolvePrincipalName(UserPrincipal principal) {
        if (principal == null) return "Administrator";
        if (principal.getFirstName() != null && !principal.getFirstName().isBlank()) {
            String last = principal.getLastName() != null ? principal.getLastName() : "";
            return (principal.getFirstName() + " " + last).trim();
        }
        return principal.getEmail() != null ? principal.getEmail() : "Administrator";
    }

    private String serializeSafeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }
}

