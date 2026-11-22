package com.hyrrapp.modules.support.sla.compliance.service.impl;

import com.hyrrapp.modules.support.sla.compliance.action.dto.*;
import com.hyrrapp.modules.support.sla.compliance.investigation.dto.BreachInvestigationDto;
import com.hyrrapp.modules.support.sla.compliance.service.BreachInvestigationService;
import com.hyrrapp.modules.support.sla.compliance.service.CorrectiveActionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CorrectiveActionServiceImpl implements CorrectiveActionService {

    private final BreachInvestigationService investigationService;

    private final Map<String, CorrectiveActionDto> actions = new ConcurrentHashMap<>();
    private final List<CorrectiveActionHistoryDto> historyRecords = Collections.synchronizedList(new ArrayList<>());

    {
        // Demonstration seeded corrective action
        CorrectiveActionDto demo = CorrectiveActionDto.builder()
                .id("ACT-DEMO-001")
                .investigationId("INV-DEMO-001")
                .companyId("GLOBAL")
                .title("Configure Auto-Escalation Alert for Tier-2 Unassigned Tickets")
                .description("Set up automated paging alert for high severity tickets sitting unassigned in queue past 15 minutes.")
                .category(CorrectiveActionCategory.TOOLING_AUTOMATION)
                .priority(CorrectiveActionPriority.HIGH)
                .ownerUserId(101L)
                .ownerName("Lead Support Investigator")
                .supportingTeamId("TEAM-TIER-2-TECH")
                .supportingTeamName("Tier 2 Technical Support")
                .dueDate(Instant.now().plusSeconds(7 * 86400))
                .status(CorrectiveActionStatus.IN_PROGRESS)
                .progressNotes("Alert webhook tested in staging environment.")
                .createdAt(Instant.now().minusSeconds(86400))
                .updatedAt(Instant.now().minusSeconds(3600))
                .version(1L)
                .build();
        actions.put(demo.getId(), demo);

        historyRecords.add(CorrectiveActionHistoryDto.builder()
                .id("ACT-HIST-001")
                .actionId("ACT-DEMO-001")
                .actionType("CREATED")
                .fromStatus(null)
                .toStatus(CorrectiveActionStatus.OPEN)
                .actorId(101L)
                .actorName("Lead Support Investigator")
                .notes("Action created from breach investigation findings")
                .recordedAt(Instant.now().minusSeconds(86400))
                .build());
    }

    @Override
    public CorrectiveActionDto createAction(CreateCorrectiveActionRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "create corrective action");

        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new IllegalArgumentException("Action title is required");
        }
        if (request.getDueDate() == null) {
            throw new IllegalArgumentException("Due date is required");
        }
        if (request.getOwnerUserId() == null) {
            throw new IllegalArgumentException("Owner user ID is required");
        }

        // Verify parent investigation exists and check tenant scope
        BreachInvestigationDto inv = investigationService.getInvestigationById(request.getInvestigationId(), callerCompanyScope)
                .orElseThrow(() -> new NoSuchElementException("Investigation not found: " + request.getInvestigationId()));

        String companyId = inv.getCompanyId();
        enforceTenantScope(companyId, callerCompanyScope);

        String id = "ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();

        CorrectiveActionDto action = CorrectiveActionDto.builder()
                .id(id)
                .investigationId(request.getInvestigationId())
                .companyId(companyId)
                .title(request.getTitle())
                .description(request.getDescription())
                .category(request.getCategory() != null ? request.getCategory() : CorrectiveActionCategory.OTHER)
                .priority(request.getPriority() != null ? request.getPriority() : CorrectiveActionPriority.MEDIUM)
                .ownerUserId(request.getOwnerUserId())
                .ownerName(request.getOwnerName() != null ? request.getOwnerName() : "User " + request.getOwnerUserId())
                .supportingTeamId(request.getSupportingTeamId())
                .supportingTeamName(request.getSupportingTeamName())
                .dueDate(request.getDueDate())
                .status(CorrectiveActionStatus.OPEN)
                .progressNotes("Action created")
                .createdAt(now)
                .updatedAt(now)
                .version(1L)
                .build();

        actions.put(id, action);
        recordHistory(id, "CREATED", null, CorrectiveActionStatus.OPEN, callerUserId, callerName, "Corrective action created");
        log.info("Created corrective action {} for investigation {} by {}", id, request.getInvestigationId(), callerName);
        return action;
    }

    @Override
    public CorrectiveActionDto updateAction(String actionId, UpdateCorrectiveActionRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "update corrective action");
        CorrectiveActionDto action = getRequiredAction(actionId, callerCompanyScope);

        if (action.getStatus() == CorrectiveActionStatus.VERIFIED || action.getStatus() == CorrectiveActionStatus.CANCELLED) {
            throw new IllegalStateException("Cannot edit action in status: " + action.getStatus());
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) action.setTitle(request.getTitle());
        if (request.getDescription() != null) action.setDescription(request.getDescription());
        if (request.getCategory() != null) action.setCategory(request.getCategory());
        if (request.getPriority() != null) action.setPriority(request.getPriority());
        if (request.getOwnerUserId() != null) {
            action.setOwnerUserId(request.getOwnerUserId());
            if (request.getOwnerName() != null) action.setOwnerName(request.getOwnerName());
        }
        if (request.getSupportingTeamId() != null) action.setSupportingTeamId(request.getSupportingTeamId());
        if (request.getSupportingTeamName() != null) action.setSupportingTeamName(request.getSupportingTeamName());
        if (request.getDueDate() != null) action.setDueDate(request.getDueDate());

        action.setUpdatedAt(Instant.now());
        action.setVersion(action.getVersion() + 1);

        recordHistory(actionId, "UPDATED", action.getStatus(), action.getStatus(), callerUserId, callerName, "Action details updated");
        return action;
    }

    @Override
    public CorrectiveActionDto updateProgress(String actionId, ActionProgressUpdateRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "update progress on corrective action");
        CorrectiveActionDto action = getRequiredAction(actionId, callerCompanyScope);

        if (request.getProgressNotes() != null) {
            action.setProgressNotes(request.getProgressNotes());
        }
        if (request.getBlockers() != null) {
            action.setBlockers(request.getBlockers());
        }

        CorrectiveActionStatus oldStatus = action.getStatus();
        if (request.getNewStatus() != null && request.getNewStatus() != oldStatus) {
            action.setStatus(request.getNewStatus());
            recordHistory(actionId, "STATUS_CHANGE", oldStatus, request.getNewStatus(), callerUserId, callerName,
                    "Status changed with progress update: " + request.getProgressNotes());
        } else {
            recordHistory(actionId, "PROGRESS_NOTE", oldStatus, oldStatus, callerUserId, callerName, request.getProgressNotes());
        }

        action.setUpdatedAt(Instant.now());
        action.setVersion(action.getVersion() + 1);
        return action;
    }

    @Override
    public CorrectiveActionDto completeAction(String actionId, ActionCompletionRequest request, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "complete corrective action");
        CorrectiveActionDto action = getRequiredAction(actionId, callerCompanyScope);

        if (action.getStatus() == CorrectiveActionStatus.VERIFIED || action.getStatus() == CorrectiveActionStatus.CANCELLED) {
            throw new IllegalStateException("Cannot complete action in status: " + action.getStatus());
        }

        CorrectiveActionStatus oldStatus = action.getStatus();
        action.setStatus(CorrectiveActionStatus.AWAITING_VERIFICATION);
        action.setCompletionNotes(request.getCompletionNotes());
        if (request.getCompletionEvidenceReferences() != null) {
            action.setCompletionEvidenceReferences(new ArrayList<>(request.getCompletionEvidenceReferences()));
        }
        action.setCompletedAt(Instant.now());
        action.setUpdatedAt(Instant.now());
        action.setVersion(action.getVersion() + 1);

        recordHistory(actionId, "COMPLETED", oldStatus, CorrectiveActionStatus.AWAITING_VERIFICATION, callerUserId, callerName,
                "Action marked completed, awaiting independent verification: " + request.getCompletionNotes());
        return action;
    }

    @Override
    public CorrectiveActionDto verifyAction(String actionId, ActionVerificationRequest request, Long verifierUserId, String verifierName, String verifierRole, String callerCompanyScope) {
        enforceNotAuditor(verifierRole, "verify corrective action");
        CorrectiveActionDto action = getRequiredAction(actionId, callerCompanyScope);

        action.setVerifierUserId(verifierUserId);
        action.setVerifierName(verifierName);
        action.setVerificationDecision(request.getDecision());
        action.setVerificationNotes(request.getNotes());
        action.setVerifiedAt(Instant.now());

        CorrectiveActionStatus oldStatus = action.getStatus();
        if (request.getDecision() == VerificationDecision.VERIFIED_EFFECTIVE) {
            action.setStatus(CorrectiveActionStatus.VERIFIED);
            recordHistory(actionId, "VERIFIED_EFFECTIVE", oldStatus, CorrectiveActionStatus.VERIFIED, verifierUserId, verifierName,
                    "Action verified effective: " + request.getNotes());
        } else {
            action.setStatus(CorrectiveActionStatus.REOPENED);
            recordHistory(actionId, "VERIFICATION_FAILED", oldStatus, CorrectiveActionStatus.REOPENED, verifierUserId, verifierName,
                    "Verification failed, reopened for further action: " + request.getNotes());
        }

        action.setUpdatedAt(Instant.now());
        action.setVersion(action.getVersion() + 1);
        return action;
    }

    @Override
    public CorrectiveActionDto reopenAction(String actionId, String reason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "reopen corrective action");
        CorrectiveActionDto action = getRequiredAction(actionId, callerCompanyScope);

        CorrectiveActionStatus oldStatus = action.getStatus();
        action.setStatus(CorrectiveActionStatus.REOPENED);
        action.setUpdatedAt(Instant.now());
        action.setVersion(action.getVersion() + 1);

        recordHistory(actionId, "REOPENED", oldStatus, CorrectiveActionStatus.REOPENED, callerUserId, callerName, reason);
        return action;
    }

    @Override
    public CorrectiveActionDto cancelAction(String actionId, String reason, Long callerUserId, String callerName, String callerRole, String callerCompanyScope) {
        enforceNotAuditor(callerRole, "cancel corrective action");
        CorrectiveActionDto action = getRequiredAction(actionId, callerCompanyScope);

        CorrectiveActionStatus oldStatus = action.getStatus();
        action.setStatus(CorrectiveActionStatus.CANCELLED);
        action.setUpdatedAt(Instant.now());
        action.setVersion(action.getVersion() + 1);

        recordHistory(actionId, "CANCELLED", oldStatus, CorrectiveActionStatus.CANCELLED, callerUserId, callerName, reason);
        return action;
    }

    @Override
    public Optional<CorrectiveActionDto> getActionById(String actionId, String callerCompanyScope) {
        CorrectiveActionDto action = actions.get(actionId);
        if (action == null) return Optional.empty();
        if (!isCompanyScopeAllowed(action.getCompanyId(), callerCompanyScope)) {
            return Optional.empty();
        }
        enrichOverdue(action);
        return Optional.of(action);
    }

    @Override
    public List<CorrectiveActionDto> getActionsForInvestigation(String investigationId, String callerCompanyScope) {
        return actions.values().stream()
                .filter(a -> a.getInvestigationId().equals(investigationId))
                .filter(a -> isCompanyScopeAllowed(a.getCompanyId(), callerCompanyScope))
                .peek(this::enrichOverdue)
                .sorted(Comparator.comparing(CorrectiveActionDto::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public List<CorrectiveActionDto> listActions(CorrectiveActionStatus status, CorrectiveActionPriority priority, CorrectiveActionCategory category, Long ownerUserId, String investigationId, Boolean overdueOnly, String companyId, int page, int size, String callerCompanyScope) {
        Instant now = Instant.now();
        return actions.values().stream()
                .filter(a -> isCompanyScopeAllowed(a.getCompanyId(), callerCompanyScope))
                .filter(a -> companyId == null || companyId.isBlank() || companyId.equalsIgnoreCase(a.getCompanyId()))
                .filter(a -> status == null || a.getStatus() == status)
                .filter(a -> priority == null || a.getPriority() == priority)
                .filter(a -> category == null || a.getCategory() == category)
                .filter(a -> ownerUserId == null || Objects.equals(a.getOwnerUserId(), ownerUserId))
                .filter(a -> investigationId == null || investigationId.isBlank() || a.getInvestigationId().equals(investigationId))
                .peek(this::enrichOverdue)
                .filter(a -> overdueOnly == null || !overdueOnly || a.isOverdue())
                .sorted(Comparator.comparing(CorrectiveActionDto::getDueDate))
                .skip((long) page * size)
                .limit(size)
                .collect(Collectors.toList());
    }

    @Override
    public List<CorrectiveActionHistoryDto> getActionHistory(String actionId, String callerCompanyScope) {
        getRequiredAction(actionId, callerCompanyScope);
        return historyRecords.stream()
                .filter(h -> h.getActionId().equals(actionId))
                .sorted(Comparator.comparing(CorrectiveActionHistoryDto::getRecordedAt))
                .collect(Collectors.toList());
    }

    private CorrectiveActionDto getRequiredAction(String actionId, String callerScope) {
        CorrectiveActionDto a = actions.get(actionId);
        if (a == null) {
            throw new NoSuchElementException("Corrective action not found: " + actionId);
        }
        enforceTenantScope(a.getCompanyId(), callerScope);
        enrichOverdue(a);
        return a;
    }

    private void enrichOverdue(CorrectiveActionDto a) {
        if (a.getStatus() != CorrectiveActionStatus.VERIFIED &&
            a.getStatus() != CorrectiveActionStatus.COMPLETED &&
            a.getStatus() != CorrectiveActionStatus.CANCELLED) {
            a.setOverdue(a.getDueDate() != null && a.getDueDate().isBefore(Instant.now()));
        } else {
            a.setOverdue(false);
        }
    }

    private void recordHistory(String actionId, String actionType, CorrectiveActionStatus from, CorrectiveActionStatus to, Long actorId, String actorName, String notes) {
        CorrectiveActionHistoryDto hist = CorrectiveActionHistoryDto.builder()
                .id("ACT-HIST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .actionId(actionId)
                .actionType(actionType)
                .fromStatus(from)
                .toStatus(to)
                .actorId(actorId)
                .actorName(actorName)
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

