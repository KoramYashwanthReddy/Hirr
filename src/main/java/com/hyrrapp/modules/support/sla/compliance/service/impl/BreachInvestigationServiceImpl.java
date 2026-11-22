package com.hyrrapp.modules.support.sla.compliance.service.impl;

import com.hyrrapp.modules.support.sla.compliance.investigation.dto.*;
import com.hyrrapp.modules.support.sla.compliance.service.BreachInvestigationService;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BreachInvestigationServiceImpl implements BreachInvestigationService {

    private final SlaBreachDetectionService breachDetectionService;
    private final SupportTicketService ticketService;

    private final Map<String, BreachInvestigationDto> investigations = new ConcurrentHashMap<>();
    private final List<InvestigationHistoryDto> historyRecords = Collections.synchronizedList(new ArrayList<>());
    private final AtomicLong idCounter = new AtomicLong(100);

    {
        // Demonstration seeded investigation
        BreachInvestigationDto demo = BreachInvestigationDto.builder()
                .id("INV-DEMO-001")
                .breachId("BREACH-DEMO-001")
                .ticketReference("HIRR-TEST-9901")
                .companyId("GLOBAL")
                .status(InvestigationStatus.IN_PROGRESS)
                .assignedInvestigatorId(101L)
                .assignedInvestigatorName("Lead Support Investigator")
                .summary("Investigation of Tier 2 Technical Queue Breach")
                .causeClassification(BreachCauseClassification.ROUTING_ASSIGNMENT_DELAY)
                .findings("Initial triage failed to identify Sev-1 ticket urgency; routing re-attempt timed out after 30 minutes.")
                .evidenceReferences(List.of("att-audit-001", "log-escalation-001"))
                .openedAt(Instant.now().minusSeconds(86400))
                .createdAt(Instant.now().minusSeconds(86400))
                .updatedAt(Instant.now().minusSeconds(3600))
                .version(1L)
                .build();
        investigations.put(demo.getId(), demo);

        historyRecords.add(InvestigationHistoryDto.builder()
                .id("INV-HIST-001")
                .investigationId("INV-DEMO-001")
                .actionType("OPENED")
                .fromStatus(null)
                .toStatus(InvestigationStatus.OPEN)
                .actorId(101L)
                .actorName("Lead Support Investigator")
                .actorRole("ROLE_SUPPORT_MANAGER")
                .notes("Investigation initiated following confirmed SLA breach")
                .recordedAt(Instant.now().minusSeconds(86400))
                .build());
    }

    @Override
    public BreachInvestigationDto createInvestigation(CreateInvestigationRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "create investigation");

        if (request.getBreachId() == null || request.getBreachId().isBlank()) {
            throw new IllegalArgumentException("Breach ID is required");
        }

        // Check duplicate active investigation
        boolean activeExists = investigations.values().stream()
                .anyMatch(i -> i.getBreachId().equals(request.getBreachId()) &&
                        (i.getStatus() == InvestigationStatus.OPEN ||
                         i.getStatus() == InvestigationStatus.IN_PROGRESS ||
                         i.getStatus() == InvestigationStatus.AWAITING_EVIDENCE ||
                         i.getStatus() == InvestigationStatus.AWAITING_REVIEW));
        if (activeExists) {
            throw new IllegalArgumentException("Active investigation already exists for breach: " + request.getBreachId());
        }

        // Lookup breach and ticket context
        String ticketRef = "UNKNOWN";
        String companyId = "GLOBAL";

        Optional<SlaBreachRecordDto> breachOpt = breachDetectionService.getBreachById(request.getBreachId());
        if (breachOpt.isPresent()) {
            ticketRef = breachOpt.get().getTicketReference();
            Optional<TicketDto> ticketOpt = ticketService.findTicketByReference(ticketRef);
            if (ticketOpt.isPresent()) {
                companyId = ticketOpt.get().getCompanyId();
            }
        }

        enforceTenantScope(companyId, callerCompanyScope);

        String id = "INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();

        BreachInvestigationDto inv = BreachInvestigationDto.builder()
                .id(id)
                .breachId(request.getBreachId())
                .ticketReference(ticketRef)
                .companyId(companyId)
                .status(InvestigationStatus.OPEN)
                .assignedInvestigatorId(request.getAssignedInvestigatorId() != null ? request.getAssignedInvestigatorId() : callerUserId)
                .assignedInvestigatorName(request.getAssignedInvestigatorName() != null ? request.getAssignedInvestigatorName() : callerName)
                .summary(request.getSummary())
                .causeClassification(request.getCauseClassification() != null ? request.getCauseClassification() : BreachCauseClassification.OTHER_UNDETERMINED)
                .findings(request.getFindings())
                .evidenceReferences(request.getEvidenceReferences() != null ? new ArrayList<>(request.getEvidenceReferences()) : new ArrayList<>())
                .openedAt(now)
                .createdAt(now)
                .updatedAt(now)
                .version(1L)
                .build();

        investigations.put(id, inv);

        recordHistory(id, "OPENED", null, InvestigationStatus.OPEN, callerUserId, callerName, callerRole, "Investigation opened");
        log.info("Created breach investigation {} for breach {} by {}", id, request.getBreachId(), callerName);
        return inv;
    }

    @Override
    public BreachInvestigationDto updateInvestigation(String investigationId, UpdateInvestigationRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "update investigation");
        BreachInvestigationDto inv = getRequiredInvestigation(investigationId, callerCompanyScope);

        if (inv.getStatus() == InvestigationStatus.COMPLETED || inv.getStatus() == InvestigationStatus.CANCELLED) {
            throw new IllegalStateException("Cannot update investigation in terminal state: " + inv.getStatus());
        }

        if (request.getSummary() != null) inv.setSummary(request.getSummary());
        if (request.getCauseClassification() != null) inv.setCauseClassification(request.getCauseClassification());
        if (request.getFindings() != null) inv.setFindings(request.getFindings());
        if (request.getEvidenceReferences() != null) inv.setEvidenceReferences(new ArrayList<>(request.getEvidenceReferences()));

        inv.setUpdatedAt(Instant.now());
        inv.setVersion(inv.getVersion() + 1);

        recordHistory(investigationId, "UPDATED", inv.getStatus(), inv.getStatus(), callerUserId, callerName, callerRole, "Investigation findings updated");
        return inv;
    }

    @Override
    public BreachInvestigationDto assignInvestigator(String investigationId, AssignInvestigatorRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "assign investigator");
        BreachInvestigationDto inv = getRequiredInvestigation(investigationId, callerCompanyScope);

        inv.setAssignedInvestigatorId(request.getInvestigatorId());
        if (request.getInvestigatorName() != null) {
            inv.setAssignedInvestigatorName(request.getInvestigatorName());
        }
        inv.setUpdatedAt(Instant.now());
        inv.setVersion(inv.getVersion() + 1);

        recordHistory(investigationId, "ASSIGNED", inv.getStatus(), inv.getStatus(), callerUserId, callerName, callerRole,
                "Assigned investigator: " + request.getInvestigatorName() + (request.getReason() != null ? " (" + request.getReason() + ")" : ""));
        return inv;
    }

    @Override
    public BreachInvestigationDto transitionStatus(String investigationId, InvestigationStatus targetStatus, String reason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "transition investigation status");
        BreachInvestigationDto inv = getRequiredInvestigation(investigationId, callerCompanyScope);

        InvestigationStatus current = inv.getStatus();
        if (current == targetStatus) return inv;

        // Validation of state machine transitions
        if (current == InvestigationStatus.COMPLETED || current == InvestigationStatus.CANCELLED) {
            throw new IllegalStateException("Cannot transition from terminal state: " + current);
        }

        inv.setStatus(targetStatus);
        inv.setUpdatedAt(Instant.now());
        inv.setVersion(inv.getVersion() + 1);

        if (targetStatus == InvestigationStatus.COMPLETED) {
            inv.setCompletedAt(Instant.now());
        } else if (targetStatus == InvestigationStatus.CANCELLED) {
            inv.setCancelledAt(Instant.now());
        }

        recordHistory(investigationId, "STATUS_CHANGE", current, targetStatus, callerUserId, callerName, callerRole, reason);
        return inv;
    }

    @Override
    public BreachInvestigationDto reviewInvestigation(String investigationId, ReviewInvestigationRequest request, Long reviewerId, String reviewerName, String reviewerRole, String callerCompanyScope) {
        enforceNotAuditor(reviewerRole, "review investigation");
        BreachInvestigationDto inv = getRequiredInvestigation(investigationId, callerCompanyScope);

        inv.setReviewerId(reviewerId);
        inv.setReviewerName(reviewerName);
        inv.setReviewDecision(request.getDecision());
        inv.setReviewNotes(request.getNotes());
        inv.setReviewedAt(Instant.now());
        inv.setUpdatedAt(Instant.now());
        inv.setVersion(inv.getVersion() + 1);

        InvestigationStatus from = inv.getStatus();
        if (request.getDecision() == ReviewDecision.APPROVED) {
            inv.setStatus(InvestigationStatus.COMPLETED);
            inv.setCompletedAt(Instant.now());
            recordHistory(investigationId, "REVIEW_APPROVED", from, InvestigationStatus.COMPLETED, reviewerId, reviewerName, reviewerRole, request.getNotes());
        } else {
            inv.setStatus(InvestigationStatus.IN_PROGRESS);
            recordHistory(investigationId, "REVIEW_CHANGES_REQUESTED", from, InvestigationStatus.IN_PROGRESS, reviewerId, reviewerName, reviewerRole, request.getNotes());
        }

        return inv;
    }

    @Override
    public BreachInvestigationDto completeInvestigation(String investigationId, String completionNotes, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        return transitionStatus(investigationId, InvestigationStatus.COMPLETED, completionNotes, callerUserId, callerName, callerRole, callerCompanyScope);
    }

    @Override
    public BreachInvestigationDto cancelInvestigation(String investigationId, String cancelReason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        return transitionStatus(investigationId, InvestigationStatus.CANCELLED, cancelReason, callerUserId, callerName, callerRole, callerCompanyScope);
    }

    @Override
    public Optional<BreachInvestigationDto> getInvestigationById(String investigationId, String callerCompanyScope) {
        BreachInvestigationDto inv = investigations.get(investigationId);
        if (inv == null) return Optional.empty();
        if (!isCompanyScopeAllowed(inv.getCompanyId(), callerCompanyScope)) {
            return Optional.empty();
        }
        return Optional.of(inv);
    }

    @Override
    public Optional<BreachInvestigationDto> getInvestigationByBreachId(String breachId, String callerCompanyScope) {
        return investigations.values().stream()
                .filter(i -> i.getBreachId().equals(breachId))
                .filter(i -> isCompanyScopeAllowed(i.getCompanyId(), callerCompanyScope))
                .findFirst();
    }

    @Override
    public List<BreachInvestigationDto> listInvestigations(InvestigationStatus status, BreachCauseClassification cause, String ticketReference, String companyId, int page, int size, String callerCompanyScope) {
        return investigations.values().stream()
                .filter(i -> isCompanyScopeAllowed(i.getCompanyId(), callerCompanyScope))
                .filter(i -> companyId == null || companyId.isBlank() || companyId.equalsIgnoreCase(i.getCompanyId()))
                .filter(i -> status == null || i.getStatus() == status)
                .filter(i -> cause == null || i.getCauseClassification() == cause)
                .filter(i -> ticketReference == null || ticketReference.isBlank() || ticketReference.equalsIgnoreCase(i.getTicketReference()))
                .sorted(Comparator.comparing(BreachInvestigationDto::getCreatedAt).reversed())
                .skip((long) page * size)
                .limit(size)
                .collect(Collectors.toList());
    }

    @Override
    public List<InvestigationHistoryDto> getInvestigationHistory(String investigationId, String callerCompanyScope) {
        getRequiredInvestigation(investigationId, callerCompanyScope); // Validates existence and tenant scope
        return historyRecords.stream()
                .filter(h -> h.getInvestigationId().equals(investigationId))
                .sorted(Comparator.comparing(InvestigationHistoryDto::getRecordedAt))
                .collect(Collectors.toList());
    }

    private BreachInvestigationDto getRequiredInvestigation(String id, String callerScope) {
        BreachInvestigationDto inv = investigations.get(id);
        if (inv == null) {
            throw new NoSuchElementException("Investigation not found: " + id);
        }
        enforceTenantScope(inv.getCompanyId(), callerScope);
        return inv;
    }

    private void recordHistory(String invId, String action, InvestigationStatus from, InvestigationStatus to, Long actorId, String actorName, String actorRole, String notes) {
        InvestigationHistoryDto hist = InvestigationHistoryDto.builder()
                .id("INV-HIST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .investigationId(invId)
                .actionType(action)
                .fromStatus(from)
                .toStatus(to)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .notes(notes)
                .recordedAt(Instant.now())
                .build();
        historyRecords.add(hist);
    }

    private void enforceNotAuditor(String role, String operation) {
        if (role != null && (role.equals("ROLE_SUPPORT_QUALITY_AUDITOR") || role.equals("ROLE_SUPPORT_AUDITOR"))) {
            throw new SecurityException("Auditor Zero-Mutation Guard: Auditor cannot " + operation);
        }
    }

    private void enforceTenantScope(String resourceScope, String callerScope) {
        if (callerScope == null || callerScope.isBlank()
                || (resourceScope != null && !resourceScope.isBlank() && !"GLOBAL".equalsIgnoreCase(callerScope)
                && !resourceScope.equalsIgnoreCase(callerScope))) {
            throw new SecurityException("Tenant access violation: Caller scope " + callerScope + " cannot access " + resourceScope);
        }
    }

    private boolean isCompanyScopeAllowed(String resourceScope, String callerScope) {
        if (callerScope == null || callerScope.isBlank()) return false;
        if ("GLOBAL".equalsIgnoreCase(callerScope)) return true;
        if (resourceScope == null || "GLOBAL".equalsIgnoreCase(resourceScope)) return false;
        return callerScope.equalsIgnoreCase(resourceScope);
    }
}

