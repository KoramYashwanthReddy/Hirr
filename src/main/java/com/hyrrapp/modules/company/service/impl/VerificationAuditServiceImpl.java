package com.hyrrapp.modules.company.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationAuditEventRepository;
import com.hyrrapp.modules.company.repository.VerificationDocumentRepository;
import com.hyrrapp.modules.company.repository.VerificationStageRepository;
import com.hyrrapp.modules.company.service.VerificationAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationAuditServiceImpl implements VerificationAuditService {

    private final VerificationAuditEventRepository auditEventRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationStageRepository stageRepository;
    private final ObjectMapper objectMapper;

    private static final Pattern SENSITIVE_PATTERN = Pattern.compile("(?i)(password|token|secret|key|bearer|credit_card)");

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public VerificationAuditEvent recordEvent(VerificationAuditEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("Audit event cannot be null");
        }
        try {
            return auditEventRepository.save(event);
        } catch (Exception e) {
            log.error("CRITICAL: Failed to persist audit event action={} caseId={}: {}",
                    event.getAction(),
                    event.getVerificationCase() != null ? event.getVerificationCase().getId() : null,
                    e.getMessage(), e);
            throw new IllegalStateException("Failed to commit audit record for action: " + event.getAction(), e);
        }
    }

    @Override
    @Transactional
    public VerificationAuditEvent recordLifecycleEvent(
            CompanyVerificationCase vCase,
            String action,
            String stage,
            String previousStatus,
            String newStatus,
            String details,
            String reason,
            User actor) {

        String actorEmail = actor != null ? actor.getEmail() : "system@hyrrapp.com";
        Long actorId = actor != null ? actor.getId() : null;
        String actorType = actor != null && actor.getRole() != null ? actor.getRole().name() : "SYSTEM";

        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .eventCategory("LIFECYCLE")
                .action(action)
                .stage(stage)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .details(details)
                .reason(reason)
                .actorEmail(actorEmail)
                .actorId(actorId)
                .actorType(actorType)
                .outcome("SUCCESS")
                .isCompanyFacing(true)
                .build();

        return auditEventRepository.save(event);
    }

    @Override
    @Transactional
    public VerificationAuditEvent recordFieldChange(
            CompanyVerificationCase vCase,
            String fieldName,
            String previousValue,
            String newValue,
            User actor,
            String reason,
            boolean isCompanyFacing) {

        if (Objects.equals(previousValue, newValue)) {
            // No-op detection: do not clutter audit logs if value didn't actually change
            return null;
        }

        String safePrev = sanitizeValue(fieldName, previousValue);
        String safeNew = sanitizeValue(fieldName, newValue);

        String actorEmail = actor != null ? actor.getEmail() : "system@hyrrapp.com";
        Long actorId = actor != null ? actor.getId() : null;
        String actorType = actor != null && actor.getRole() != null ? actor.getRole().name() : "USER";

        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .eventCategory("FIELD_CHANGE")
                .action("FIELD_MODIFIED")
                .fieldName(fieldName)
                .previousValue(safePrev)
                .newValue(safeNew)
                .stage(vCase != null && vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "GENERAL")
                .reason(reason != null ? reason : "Field updated in verification application")
                .details("Changed " + fieldName + " from '" + truncateForDetails(safePrev) + "' to '" + truncateForDetails(safeNew) + "'")
                .actorEmail(actorEmail)
                .actorId(actorId)
                .actorType(actorType)
                .outcome("SUCCESS")
                .isCompanyFacing(isCompanyFacing)
                .build();

        return auditEventRepository.save(event);
    }

    @Override
    @Transactional
    public VerificationAuditEvent recordDecisionWithSnapshot(
            CompanyVerificationCase vCase,
            String decisionType,
            String stage,
            String reason,
            User actor,
            String outcome,
            String notes) {

        if (vCase == null) {
            throw new IllegalArgumentException("Verification case cannot be null for decision snapshot");
        }

        // 1. Gather all active evidence documents for the case
        List<VerificationDocument> activeDocs = documentRepository
                .findByVerificationCaseIdAndIsArchivedFalseOrderByUploadedAtDesc(vCase.getId());

        List<EvidenceDocumentSnapshotDto> evidenceSnapshots = activeDocs.stream().map(doc -> EvidenceDocumentSnapshotDto.builder()
                .documentId(doc.getId())
                .documentType(doc.getDocumentType() != null ? doc.getDocumentType().name() : null)
                .versionNumber(doc.getVersionNumber())
                .originalFileName(doc.getOriginalFileName())
                .fileSize(doc.getFileSize())
                .mimeType(doc.getMimeType())
                .checksum(doc.getChecksum())
                .validationStatus(doc.getValidationStatus())
                .status(doc.getStatus() != null ? doc.getStatus().name() : null)
                .uploadedByEmail(doc.getUploadedBy() != null ? doc.getUploadedBy().getEmail() : null)
                .uploadedAt(doc.getUploadedAt())
                .build()
        ).collect(Collectors.toList());

        // 2. Gather stage statuses at decision time
        Map<String, String> stageStatusMap = new LinkedHashMap<>();
        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        for (VerificationStage s : stages) {
            stageStatusMap.put(s.getStageType() != null ? s.getStageType().name() : s.getStageName(),
                    s.getStatus() != null ? s.getStatus().name() : "UNKNOWN");
        }

        String actorEmail = actor != null ? actor.getEmail() : "system@hyrrapp.com";
        Long actorId = actor != null ? actor.getId() : null;
        String actorType = actor != null && actor.getRole() != null ? actor.getRole().name() : "ADMIN";

        // 3. Build snapshot payload
        DecisionSnapshotDto snapshotDto = DecisionSnapshotDto.builder()
                .caseId(vCase.getId())
                .caseNumber(vCase.getCaseNumber())
                .companyName(vCase.getCompany() != null ? vCase.getCompany().getName() : null)
                .decisionType(decisionType)
                .stage(stage)
                .decisionActor(actorEmail)
                .decisionReason(reason)
                .outcome(outcome != null ? outcome : "SUCCESS")
                .timestamp(LocalDateTime.now())
                .activeEvidenceDocuments(evidenceSnapshots)
                .stageStatuses(stageStatusMap)
                .policyVersion("v23.1")
                .build();

        String snapshotJson = null;
        try {
            snapshotJson = objectMapper.writeValueAsString(snapshotDto);
        } catch (Exception e) {
            log.error("Failed to serialize decision evidence snapshot: {}", e.getMessage());
            snapshotJson = "{\"error\":\"Serialization failed: " + e.getMessage() + "\"}";
        }

        String action = "DECISION_" + decisionType.toUpperCase(Locale.ROOT);
        String details = "Decision " + decisionType + " recorded by " + actorEmail + (notes != null ? ": " + notes : "");

        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .eventCategory("DECISION")
                .action(action)
                .stage(stage)
                .details(details)
                .reason(reason)
                .actorEmail(actorEmail)
                .actorId(actorId)
                .actorType(actorType)
                .outcome(outcome != null ? outcome : "SUCCESS")
                .evidenceSnapshot(snapshotJson)
                .isCompanyFacing(true)
                .build();

        try {
            return auditEventRepository.save(event);
        } catch (Exception e) {
            log.error("CRITICAL: Failed to persist decision audit snapshot for case {}: {}", vCase.getId(), e.getMessage());
            throw new IllegalStateException("Failed to persist mandatory decision audit record", e);
        }
    }

    @Override
    @Transactional
    public VerificationAuditEvent recordEvidenceEvent(
            CompanyVerificationCase vCase,
            VerificationDocument document,
            String action,
            String details,
            User actor,
            String previousStatus,
            String newStatus) {

        String actorEmail = actor != null ? actor.getEmail() : "system@hyrrapp.com";
        Long actorId = actor != null ? actor.getId() : null;
        String actorType = actor != null && actor.getRole() != null ? actor.getRole().name() : "USER";

        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .eventCategory("EVIDENCE")
                .action(action)
                .stage(document != null && document.getVerificationStage() != null && document.getVerificationStage().getStageType() != null
                        ? document.getVerificationStage().getStageType().name() : "DOCUMENT_SUBMISSION")
                .documentId(document != null ? document.getId() : null)
                .documentVersion(document != null ? document.getVersionNumber() : 1)
                .documentChecksum(document != null ? document.getChecksum() : null)
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .details(details)
                .actorEmail(actorEmail)
                .actorId(actorId)
                .actorType(actorType)
                .outcome("SUCCESS")
                .isCompanyFacing(true)
                .build();

        return auditEventRepository.save(event);
    }

    @Override
    @Transactional
    public VerificationAuditEvent recordSecurityAudit(
            CompanyVerificationCase vCase,
            String action,
            String details,
            String outcome,
            String reason,
            String actorEmail,
            Long actorId) {

        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .eventCategory("SECURITY")
                .action(action)
                .stage("SECURITY")
                .details(details)
                .reason(reason)
                .actorEmail(actorEmail != null ? actorEmail : "ANONYMOUS")
                .actorId(actorId)
                .actorType("SECURITY_MONITOR")
                .outcome(outcome != null ? outcome : "DENIED")
                .isCompanyFacing(false) // Security events are strictly internal
                .build();

        return auditEventRepository.save(event);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditTimelineEventDto> getTimelineForCase(
            Long caseId,
            String category,
            String stage,
            Pageable pageable,
            boolean internalView) {

        Pageable bounded = PageRequest.of(
                Math.max(0, pageable.getPageNumber()),
                Math.min(100, Math.max(1, pageable.getPageSize())),
                Sort.by("createdAt").descending().and(Sort.by("id").descending())
        );

        Page<VerificationAuditEvent> page;
        if (!internalView) {
            page = auditEventRepository.findByVerificationCaseIdAndIsCompanyFacingTrue(caseId, bounded);
        } else if (category != null && !category.isBlank()) {
            page = auditEventRepository.findByVerificationCaseIdAndEventCategory(caseId, category.trim().toUpperCase(), bounded);
        } else {
            page = auditEventRepository.findByVerificationCaseId(caseId, bounded);
        }

        return PageResponse.of(page, e -> mapToTimelineEventDto(e, internalView));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DecisionSnapshotDto> getDecisionHistory(Long caseId) {
        List<VerificationAuditEvent> events = auditEventRepository.findDecisionSnapshotsByCaseId(caseId);
        List<DecisionSnapshotDto> snapshots = new ArrayList<>();

        for (VerificationAuditEvent e : events) {
            if (e.getEvidenceSnapshot() != null && !e.getEvidenceSnapshot().isBlank()) {
                try {
                    DecisionSnapshotDto dto = objectMapper.readValue(e.getEvidenceSnapshot(), DecisionSnapshotDto.class);
                    dto.setDecisionEventId(e.getId());
                    if (dto.getTimestamp() == null) {
                        dto.setTimestamp(e.getCreatedAt());
                    }
                    snapshots.add(dto);
                } catch (Exception ex) {
                    log.warn("Could not deserialize decision snapshot for audit event {}: {}", e.getId(), ex.getMessage());
                }
            }
        }
        return snapshots;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<FieldChangeHistoryDto> getFieldChangeHistory(Long caseId, Pageable pageable) {
        Pageable bounded = PageRequest.of(
                Math.max(0, pageable.getPageNumber()),
                Math.min(100, Math.max(1, pageable.getPageSize())),
                Sort.by("createdAt").descending()
        );

        Page<VerificationAuditEvent> page = auditEventRepository.findByVerificationCaseIdAndEventCategory(
                caseId, "FIELD_CHANGE", bounded);

        return PageResponse.of(page, e -> FieldChangeHistoryDto.builder()
                .id(e.getId())
                .caseId(caseId)
                .fieldName(e.getFieldName())
                .previousValue(e.getPreviousValue())
                .newValue(e.getNewValue())
                .actorEmail(e.getActorEmail())
                .reason(e.getReason())
                .timestamp(e.getCreatedAt())
                .build());
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentEvidenceHistoryDto getEvidenceHistory(Long caseId, Long documentId) {
        VerificationDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with ID: " + documentId));

        if (!doc.getVerificationCase().getId().equals(caseId)) {
            throw new BadRequestException("Document " + documentId + " does not belong to case " + caseId);
        }

        List<VerificationAuditEvent> events = auditEventRepository.findByDocumentIdOrderByCreatedAtDesc(documentId);
        List<AuditTimelineEventDto> timelineEvents = events.stream()
                .map(e -> mapToTimelineEventDto(e, true))
                .collect(Collectors.toList());

        // Also fetch prior versions with the same case and document type
        List<VerificationDocument> allVersions = documentRepository
                .findByVerificationCaseIdAndDocumentTypeOrderByVersionNumberDesc(caseId, doc.getDocumentType());

        List<EvidenceDocumentSnapshotDto> priorVersions = allVersions.stream()
                .map(v -> EvidenceDocumentSnapshotDto.builder()
                        .documentId(v.getId())
                        .documentType(v.getDocumentType().name())
                        .versionNumber(v.getVersionNumber())
                        .originalFileName(v.getOriginalFileName())
                        .fileSize(v.getFileSize())
                        .mimeType(v.getMimeType())
                        .checksum(v.getChecksum())
                        .validationStatus(v.getValidationStatus())
                        .status(v.getStatus() != null ? v.getStatus().name() : null)
                        .uploadedByEmail(v.getUploadedBy() != null ? v.getUploadedBy().getEmail() : null)
                        .uploadedAt(v.getUploadedAt())
                        .build())
                .collect(Collectors.toList());

        return DocumentEvidenceHistoryDto.builder()
                .documentId(doc.getId())
                .caseId(caseId)
                .documentType(doc.getDocumentType() != null ? doc.getDocumentType().name() : null)
                .currentVersion(doc.getVersionNumber())
                .originalFileName(doc.getOriginalFileName())
                .checksum(doc.getChecksum())
                .fileSize(doc.getFileSize())
                .mimeType(doc.getMimeType())
                .status(doc.getStatus() != null ? doc.getStatus().name() : null)
                .validationStatus(doc.getValidationStatus())
                .uploadedByEmail(doc.getUploadedBy() != null ? doc.getUploadedBy().getEmail() : null)
                .uploadedAt(doc.getUploadedAt())
                .historyEvents(timelineEvents)
                .priorVersions(priorVersions)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditTimelineEventDto> searchAuditEvents(
            AuditSearchCriteria criteria,
            Pageable pageable,
            boolean internalView) {

        Pageable bounded = PageRequest.of(
                Math.max(0, pageable.getPageNumber()),
                Math.min(100, Math.max(1, pageable.getPageSize())),
                Sort.by("createdAt").descending().and(Sort.by("id").descending())
        );

        Boolean onlyFacing = !internalView ? Boolean.TRUE : criteria.getOnlyCompanyFacing();

        Page<VerificationAuditEvent> page = auditEventRepository.searchAuditEvents(
                criteria.getCaseId(),
                criteria.getCompanyId(),
                criteria.getCategory(),
                criteria.getStage(),
                criteria.getActorEmail(),
                criteria.getOutcome(),
                onlyFacing,
                criteria.getFromDate(),
                criteria.getToDate(),
                bounded
        );

        return PageResponse.of(page, e -> mapToTimelineEventDto(e, internalView));
    }

    @Override
    @Transactional(readOnly = true)
    public String exportAuditTrail(Long caseId, String format, boolean internalView) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        List<VerificationAuditEvent> events;
        if (!internalView) {
            events = auditEventRepository.findByVerificationCaseIdAndIsCompanyFacingTrue(
                    caseId, PageRequest.of(0, 1000, Sort.by("createdAt").ascending())).getContent();
        } else {
            events = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseId);
            // Reverse to chronological order for export
            Collections.reverse(events);
        }

        List<AuditTimelineEventDto> dtoList = events.stream()
                .map(e -> mapToTimelineEventDto(e, internalView))
                .collect(Collectors.toList());

        if ("csv".equalsIgnoreCase(format)) {
            StringBuilder sb = new StringBuilder();
            sb.append("Timestamp,EventCategory,Action,Stage,Actor,Outcome,Details,Reason\n");
            for (AuditTimelineEventDto dto : dtoList) {
                sb.append(escapeCsv(dto.getCreatedAt() != null ? dto.getCreatedAt().toString() : "")).append(",")
                  .append(escapeCsv(dto.getEventCategory())).append(",")
                  .append(escapeCsv(dto.getAction())).append(",")
                  .append(escapeCsv(dto.getStage())).append(",")
                  .append(escapeCsv(dto.getActorEmail())).append(",")
                  .append(escapeCsv(dto.getOutcome())).append(",")
                  .append(escapeCsv(dto.getDetails())).append(",")
                  .append(escapeCsv(dto.getReason())).append("\n");
            }
            return sb.toString();
        }

        try {
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(dtoList);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize audit export to JSON", e);
        }
    }

    private AuditTimelineEventDto mapToTimelineEventDto(VerificationAuditEvent e, boolean internalView) {
        // Redact internal notes and sensitive reviewer discussion if company facing
        String details = e.getDetails();
        String actorEmail = e.getActorEmail();

        if (!internalView && "NOTE_ADDED".equals(e.getAction())) {
            details = "Verification reviewer added internal assessment.";
            actorEmail = "Compliance Team";
        }

        return AuditTimelineEventDto.builder()
                .id(e.getId())
                .caseId(e.getVerificationCase() != null ? e.getVerificationCase().getId() : null)
                .caseNumber(e.getVerificationCase() != null ? e.getVerificationCase().getCaseNumber() : null)
                .companyId(e.getVerificationCase() != null && e.getVerificationCase().getCompany() != null
                        ? e.getVerificationCase().getCompany().getId() : null)
                .companyName(e.getVerificationCase() != null && e.getVerificationCase().getCompany() != null
                        ? e.getVerificationCase().getCompany().getName() : null)
                .eventCategory(e.getEventCategory())
                .action(e.getAction())
                .stage(e.getStage())
                .actorEmail(actorEmail)
                .actorId(internalView ? e.getActorId() : null)
                .actorType(e.getActorType())
                .previousStatus(e.getPreviousStatus())
                .newStatus(e.getNewStatus())
                .outcome(e.getOutcome())
                .reason(e.getReason())
                .details(details)
                .fieldName(e.getFieldName())
                .previousValue(e.getPreviousValue())
                .newValue(e.getNewValue())
                .documentId(e.getDocumentId())
                .documentVersion(e.getDocumentVersion())
                .documentChecksum(e.getDocumentChecksum())
                .evidenceSnapshot(internalView ? e.getEvidenceSnapshot() : null)
                .isCompanyFacing(e.isCompanyFacing())
                .correlationId(internalView ? e.getCorrelationId() : null)
                .createdAt(e.getCreatedAt())
                .build();
    }

    private String sanitizeValue(String fieldName, String value) {
        if (value == null) return null;
        if (SENSITIVE_PATTERN.matcher(fieldName).find()) {
            return "[REDACTED_SENSITIVE]";
        }
        return value.trim();
    }

    private String truncateForDetails(String val) {
        if (val == null) return "null";
        if (val.length() > 50) {
            return val.substring(0, 47) + "...";
        }
        return val;
    }

    private String escapeCsv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}
