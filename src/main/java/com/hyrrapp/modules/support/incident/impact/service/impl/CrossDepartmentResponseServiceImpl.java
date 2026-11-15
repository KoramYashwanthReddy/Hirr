package com.hyrrapp.modules.support.incident.impact.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.department.repository.SupportDepartmentRepository;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentTimelineEventEntity;
import com.hyrrapp.modules.support.incident.impact.dto.*;
import com.hyrrapp.modules.support.incident.impact.entity.*;
import com.hyrrapp.modules.support.incident.impact.repository.*;
import com.hyrrapp.modules.support.incident.impact.service.CrossDepartmentResponseService;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentTimelineEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CrossDepartmentResponseServiceImpl implements CrossDepartmentResponseService {

    private final MajorIncidentRepository incidentRepository;
    private final IncidentDepartmentParticipationRepository participationRepository;
    private final IncidentResponseRequestRepository responseRequestRepository;
    private final IncidentResponseDependencyRepository dependencyRepository;
    private final MajorIncidentTimelineEventRepository timelineEventRepository;
    private final SupportDepartmentRepository departmentRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public DepartmentParticipationResponse requestParticipation(Long incidentId, RequestDepartmentParticipationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canRequestDepartmentParticipation(incidentId)) {
            throw new AccessDeniedException("User is not authorized to request department participation");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);

        // Prevent duplicate active participation for same department
        participationRepository.findByIncidentIdAndDepartmentName(incident.getId(), req.getDepartmentName())
                .ifPresent(existing -> {
                    if (!"CANCELLED".equals(existing.getStatus())) {
                        throw new IllegalStateException("Department " + req.getDepartmentName() + " is already participating in this incident (Status: " + existing.getStatus() + ")");
                    }
                });

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentDepartmentParticipationEntity entity = IncidentDepartmentParticipationEntity.builder()
                .incidentId(incident.getId())
                .incidentReference(incident.getIncidentReference())
                .departmentId(req.getDepartmentId())
                .departmentName(req.getDepartmentName())
                .coordinatorId(req.getCoordinatorId())
                .coordinatorName(req.getCoordinatorName())
                .coordinatorEmail(req.getCoordinatorEmail())
                .status("REQUESTED")
                .assignedResponsibilities(req.getAssignedResponsibilities())
                .requestedContribution(req.getRequestedContribution())
                .requestedById(actorId)
                .requestedByName(actorName)
                .internalNotes(req.getInternalNotes())
                .build();

        IncidentDepartmentParticipationEntity saved = participationRepository.save(entity);

        emitTimelineEvent(incident.getId(), incident.getIncidentReference(), "DEPARTMENT_PARTICIPATION_REQUESTED",
                "Participation requested from " + saved.getDepartmentName() + ": " + saved.getAssignedResponsibilities(),
                actorId, actorName, actorRole);

        return mapParticipationToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DepartmentParticipationResponse> getDepartmentParticipations(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("User is not authorized to view department participations");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);
        return participationRepository.findByIncidentIdOrderByRequestedAtAsc(incident.getId()).stream()
                .map(this::mapParticipationToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public DepartmentParticipationResponse updateParticipationStatus(Long incidentId, Long participationId, UpdateDepartmentParticipationRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canRequestDepartmentParticipation(incidentId)) {
            throw new AccessDeniedException("User is not authorized to update department participation");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);
        IncidentDepartmentParticipationEntity participation = participationRepository.findById(participationId)
                .orElseThrow(() -> new NoSuchElementException("Department participation not found with id " + participationId));

        if (!participation.getIncidentId().equals(incident.getId())) {
            throw new IllegalArgumentException("Participation does not belong to incident " + incidentId);
        }

        String oldStatus = participation.getStatus();
        participation.setStatus(req.getStatus());

        if ("ACKNOWLEDGED".equals(req.getStatus()) && participation.getAcknowledgedAt() == null) {
            participation.setAcknowledgedAt(LocalDateTime.now());
        }
        if ("COMPLETED".equals(req.getStatus()) && participation.getCompletedAt() == null) {
            participation.setCompletedAt(LocalDateTime.now());
        }

        if (req.getAssignedResponsibilities() != null && !req.getAssignedResponsibilities().isBlank()) {
            participation.setAssignedResponsibilities(req.getAssignedResponsibilities());
        }
        if (req.getRequestedContribution() != null) {
            participation.setRequestedContribution(req.getRequestedContribution());
        }
        if (req.getCoordinatorId() != null) {
            participation.setCoordinatorId(req.getCoordinatorId());
        }
        if (req.getCoordinatorName() != null) {
            participation.setCoordinatorName(req.getCoordinatorName());
        }
        if (req.getCoordinatorEmail() != null) {
            participation.setCoordinatorEmail(req.getCoordinatorEmail());
        }
        if (req.getInternalNotes() != null) {
            participation.setInternalNotes(req.getInternalNotes());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentDepartmentParticipationEntity updated = participationRepository.save(participation);

        emitTimelineEvent(incident.getId(), incident.getIncidentReference(), "DEPARTMENT_PARTICIPATION_UPDATED",
                "Department " + updated.getDepartmentName() + " status updated from " + oldStatus + " to " + updated.getStatus(),
                actorId, actorName, actorRole);

        return mapParticipationToResponse(updated);
    }

    @Override
    @Transactional
    public IncidentResponseRequestResponse createResponseRequest(Long incidentId, CreateResponseRequestDto req, UserPrincipal principal) {
        if (!securityEvaluator.canManageResponseRequests(incidentId)) {
            throw new AccessDeniedException("User is not authorized to create response requests");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);

        String ref = generateResponseRequestReference();
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentResponseRequestEntity entity = IncidentResponseRequestEntity.builder()
                .requestReference(ref)
                .incidentId(incident.getId())
                .incidentReference(incident.getIncidentReference())
                .departmentParticipationId(req.getDepartmentParticipationId())
                .departmentName(req.getDepartmentName())
                .title(req.getTitle())
                .description(req.getDescription())
                .priority(req.getPriority() != null ? req.getPriority() : "P2_HIGH")
                .status("PENDING")
                .requestingUserId(actorId)
                .requestingUserName(actorName)
                .assignedToId(req.getAssignedToId())
                .assignedToName(req.getAssignedToName())
                .assignedToEmail(req.getAssignedToEmail())
                .dueAt(req.getDueAt())
                .version(0L)
                .build();

        IncidentResponseRequestEntity saved = responseRequestRepository.save(entity);

        emitTimelineEvent(incident.getId(), incident.getIncidentReference(), "RESPONSE_REQUEST_CREATED",
                "Response request " + saved.getRequestReference() + " created for " + saved.getDepartmentName() + ": " + saved.getTitle(),
                actorId, actorName, actorRole);

        return mapRequestToResponse(saved, List.of(), List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentResponseRequestResponse> getResponseRequests(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("User is not authorized to view response requests");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);
        List<IncidentResponseRequestEntity> requests = responseRequestRepository.findByIncidentIdOrderByCreatedAtDesc(incident.getId());

        return requests.stream().map(req -> {
            List<Long> prereqs = dependencyRepository.findByRequestId(req.getId()).stream()
                    .map(IncidentResponseDependencyEntity::getDependsOnRequestId)
                    .collect(Collectors.toList());
            List<Long> dependents = dependencyRepository.findByDependsOnRequestId(req.getId()).stream()
                    .map(IncidentResponseDependencyEntity::getRequestId)
                    .collect(Collectors.toList());
            return mapRequestToResponse(req, prereqs, dependents);
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentResponseRequestResponse getResponseRequestById(Long incidentId, Long requestId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("User is not authorized to view response requests");
        }

        IncidentResponseRequestEntity req = findRequestOrThrow(incidentId, requestId);
        List<Long> prereqs = dependencyRepository.findByRequestId(req.getId()).stream()
                .map(IncidentResponseDependencyEntity::getDependsOnRequestId)
                .collect(Collectors.toList());
        List<Long> dependents = dependencyRepository.findByDependsOnRequestId(req.getId()).stream()
                .map(IncidentResponseDependencyEntity::getRequestId)
                .collect(Collectors.toList());

        return mapRequestToResponse(req, prereqs, dependents);
    }

    @Override
    @Transactional
    public IncidentResponseRequestResponse assignResponseRequest(Long incidentId, Long requestId, AssignResponseRequestDto req, UserPrincipal principal) {
        if (!securityEvaluator.canManageResponseRequests(incidentId)) {
            throw new AccessDeniedException("User is not authorized to assign response requests");
        }

        IncidentResponseRequestEntity entity = findRequestOrThrow(incidentId, requestId);

        entity.setAssignedToId(req.getAssignedToId());
        entity.setAssignedToName(req.getAssignedToName());
        entity.setAssignedToEmail(req.getAssignedToEmail());

        if ("PENDING".equals(entity.getStatus())) {
            entity.setStatus("ACKNOWLEDGED");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentResponseRequestEntity updated = responseRequestRepository.save(entity);

        emitTimelineEvent(entity.getIncidentId(), entity.getIncidentReference(), "RESPONSE_REQUEST_ASSIGNED",
                "Response request " + entity.getRequestReference() + " assigned to " + entity.getAssignedToName(),
                actorId, actorName, actorRole);

        List<Long> prereqs = dependencyRepository.findByRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getDependsOnRequestId).collect(Collectors.toList());
        List<Long> dependents = dependencyRepository.findByDependsOnRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getRequestId).collect(Collectors.toList());

        return mapRequestToResponse(updated, prereqs, dependents);
    }

    @Override
    @Transactional
    public IncidentResponseRequestResponse updateResponseRequestStatus(Long incidentId, Long requestId, UpdateResponseRequestStatusDto req, UserPrincipal principal) {
        if (!securityEvaluator.canManageResponseRequests(incidentId)) {
            throw new AccessDeniedException("User is not authorized to update response request status");
        }

        IncidentResponseRequestEntity entity = findRequestOrThrow(incidentId, requestId);

        if (req.getExpectedVersion() != null && !req.getExpectedVersion().equals(entity.getVersion())) {
            throw new IllegalStateException("Request version conflict. Expected: "
                    + req.getExpectedVersion() + ", current: " + entity.getVersion());
        }

        String oldStatus = entity.getStatus();
        entity.setStatus(req.getStatus());

        if ("COMPLETED".equals(req.getStatus())) {
            validatePrerequisitesCompleted(entity);
            entity.setCompletedAt(LocalDateTime.now());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentResponseRequestEntity updated = responseRequestRepository.save(entity);

        emitTimelineEvent(entity.getIncidentId(), entity.getIncidentReference(), "RESPONSE_REQUEST_STATUS_CHANGED",
                "Response request " + entity.getRequestReference() + " status transitioned from " + oldStatus + " to " + updated.getStatus(),
                actorId, actorName, actorRole);

        List<Long> prereqs = dependencyRepository.findByRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getDependsOnRequestId).collect(Collectors.toList());
        List<Long> dependents = dependencyRepository.findByDependsOnRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getRequestId).collect(Collectors.toList());

        return mapRequestToResponse(updated, prereqs, dependents);
    }

    @Override
    @Transactional
    public IncidentResponseRequestResponse recordBlocker(Long incidentId, Long requestId, RecordRequestBlockerDto req, UserPrincipal principal) {
        if (!securityEvaluator.canManageResponseRequests(incidentId)) {
            throw new AccessDeniedException("User is not authorized to record response request blocker");
        }

        IncidentResponseRequestEntity entity = findRequestOrThrow(incidentId, requestId);
        entity.setStatus("BLOCKED");
        entity.setBlockerReason(req.getBlockerReason());

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentResponseRequestEntity updated = responseRequestRepository.save(entity);

        emitTimelineEvent(entity.getIncidentId(), entity.getIncidentReference(), "RESPONSE_REQUEST_BLOCKED",
                "Response request " + entity.getRequestReference() + " blocked: " + req.getBlockerReason(),
                actorId, actorName, actorRole);

        List<Long> prereqs = dependencyRepository.findByRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getDependsOnRequestId).collect(Collectors.toList());
        List<Long> dependents = dependencyRepository.findByDependsOnRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getRequestId).collect(Collectors.toList());

        return mapRequestToResponse(updated, prereqs, dependents);
    }

    @Override
    @Transactional
    public IncidentResponseRequestResponse submitResponse(Long incidentId, Long requestId, SubmitResponseRequestDto req, UserPrincipal principal) {
        if (!securityEvaluator.canManageResponseRequests(incidentId)) {
            throw new AccessDeniedException("User is not authorized to submit response");
        }

        IncidentResponseRequestEntity entity = findRequestOrThrow(incidentId, requestId);

        entity.setResponseSummary(req.getResponseSummary());
        if (Boolean.TRUE.equals(req.getMarkCompleted())) {
            validatePrerequisitesCompleted(entity);
            entity.setStatus("COMPLETED");
            entity.setCompletedAt(LocalDateTime.now());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentResponseRequestEntity updated = responseRequestRepository.save(entity);

        emitTimelineEvent(entity.getIncidentId(), entity.getIncidentReference(), "RESPONSE_REQUEST_COMPLETED",
                "Response submitted for request " + entity.getRequestReference() + " (Status: " + updated.getStatus() + ")",
                actorId, actorName, actorRole);

        List<Long> prereqs = dependencyRepository.findByRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getDependsOnRequestId).collect(Collectors.toList());
        List<Long> dependents = dependencyRepository.findByDependsOnRequestId(updated.getId()).stream()
                .map(IncidentResponseDependencyEntity::getRequestId).collect(Collectors.toList());

        return mapRequestToResponse(updated, prereqs, dependents);
    }

    @Override
    @Transactional
    public ResponseDependencyResponse addDependency(Long incidentId, AddResponseDependencyRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canManageResponseRequests(incidentId)) {
            throw new AccessDeniedException("User is not authorized to manage response dependencies");
        }

        // Validate both requests exist and belong to this incident
        IncidentResponseRequestEntity dependent = findRequestOrThrow(incidentId, req.getRequestId());
        IncidentResponseRequestEntity prerequisite = findRequestOrThrow(incidentId, req.getDependsOnRequestId());

        // Self dependency check
        if (dependent.getId().equals(prerequisite.getId())) {
            throw new IllegalArgumentException("A response request cannot depend on itself");
        }

        // Duplicate check
        if (dependencyRepository.existsByRequestIdAndDependsOnRequestId(dependent.getId(), prerequisite.getId())) {
            throw new IllegalArgumentException("Dependency already exists between " + dependent.getRequestReference() + " and " + prerequisite.getRequestReference());
        }

        // Cycle detection: check if prerequisite already depends on dependent (directly or transitively)
        checkCircularDependency(dependent.getId(), prerequisite.getId());

        String actorId = getActorId(principal);

        IncidentResponseDependencyEntity entity = IncidentResponseDependencyEntity.builder()
                .requestId(dependent.getId())
                .dependsOnRequestId(prerequisite.getId())
                .createdById(actorId)
                .build();

        IncidentResponseDependencyEntity saved = dependencyRepository.save(entity);

        return ResponseDependencyResponse.builder()
                .id(saved.getId())
                .requestId(saved.getRequestId())
                .requestReference(dependent.getRequestReference())
                .dependsOnRequestId(saved.getDependsOnRequestId())
                .dependsOnRequestReference(prerequisite.getRequestReference())
                .createdById(saved.getCreatedById())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public void removeDependency(Long incidentId, Long dependencyId, UserPrincipal principal) {
        if (!securityEvaluator.canManageResponseRequests(incidentId)) {
            throw new AccessDeniedException("User is not authorized to remove response dependencies");
        }

        IncidentResponseDependencyEntity dep = dependencyRepository.findById(dependencyId)
                .orElseThrow(() -> new NoSuchElementException("Dependency not found with id " + dependencyId));

        // Verify request belongs to incident
        findRequestOrThrow(incidentId, dep.getRequestId());

        dependencyRepository.delete(dep);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentCoordinationSummaryResponse getCoordinationSummary(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("User is not authorized to view coordination summary");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);

        List<IncidentDepartmentParticipationEntity> participations = participationRepository.findByIncidentIdOrderByRequestedAtAsc(incident.getId());
        long totalDepts = participations.size();
        long unackDepts = participations.stream().filter(p -> "REQUESTED".equals(p.getStatus())).count();

        long activeReqs = responseRequestRepository.countActiveByIncidentId(incident.getId());
        long blockedReqs = responseRequestRepository.countBlockedByIncidentId(incident.getId());
        long overdueReqs = responseRequestRepository.countOverdueByIncidentId(incident.getId(), LocalDateTime.now());
        long completedReqs = responseRequestRepository.countByIncidentIdAndStatus(incident.getId(), "COMPLETED");
        long totalReqs = responseRequestRepository.countByIncidentId(incident.getId());

        List<DepartmentParticipationResponse> deptDtos = participations.stream()
                .map(this::mapParticipationToResponse)
                .collect(Collectors.toList());

        return IncidentCoordinationSummaryResponse.builder()
                .incidentId(incident.getId())
                .incidentReference(incident.getIncidentReference())
                .totalParticipatingDepartments(totalDepts)
                .unacknowledgedDepartmentRequests(unackDepts)
                .activeResponseRequests(activeReqs)
                .blockedResponseRequests(blockedReqs)
                .overdueResponseRequests(overdueReqs)
                .completedResponseRequests(completedReqs)
                .totalResponseRequests(totalReqs)
                .departments(deptDtos)
                .build();
    }

    // =========================================================================
    // Helpers & DAG Cycle Detection
    // =========================================================================

    private String getActorId(UserPrincipal principal) {
        return principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
    }

    private String getActorName(UserPrincipal principal) {
        if (principal == null) return "System Coordinator";
        String first = principal.getFirstName() != null ? principal.getFirstName() : "";
        String last = principal.getLastName() != null ? principal.getLastName() : "";
        String full = (first + " " + last).trim();
        if (!full.isEmpty()) return full;
        return principal.getUsername() != null ? principal.getUsername() : "System Coordinator";
    }

    private String getActorRole(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_SUPPORT_MANAGER";
    }

    private void checkCircularDependency(Long dependentId, Long prerequisiteId) {
        // If prerequisiteId depends on dependentId (directly or indirectly), adding dependentId -> prerequisiteId causes a cycle!
        Set<Long> visited = new HashSet<>();
        Queue<Long> queue = new ArrayDeque<>();
        queue.add(prerequisiteId);

        while (!queue.isEmpty()) {
            Long current = queue.poll();
            if (current.equals(dependentId)) {
                throw new IllegalStateException("Circular dependency detected: response request cannot have cyclic dependencies");
            }

            if (visited.add(current)) {
                List<IncidentResponseDependencyEntity> upstreamPrereqs = dependencyRepository.findByRequestId(current);
                for (IncidentResponseDependencyEntity dep : upstreamPrereqs) {
                    queue.add(dep.getDependsOnRequestId());
                }
            }
        }
    }

    private void validatePrerequisitesCompleted(IncidentResponseRequestEntity req) {
        List<IncidentResponseDependencyEntity> prereqs = dependencyRepository.findByRequestId(req.getId());
        for (IncidentResponseDependencyEntity dep : prereqs) {
            IncidentResponseRequestEntity prereqEntity = responseRequestRepository.findById(dep.getDependsOnRequestId()).orElse(null);
            if (prereqEntity != null && !"COMPLETED".equals(prereqEntity.getStatus())) {
                throw new IllegalStateException("Cannot complete request " + req.getRequestReference()
                        + " because prerequisite request " + prereqEntity.getRequestReference()
                        + " is not yet COMPLETED (current status: " + prereqEntity.getStatus() + ")");
            }
        }
    }

    private MajorIncidentEntity findIncidentOrThrow(Long incidentId) {
        return incidentRepository.findById(incidentId)
                .orElseThrow(() -> new NoSuchElementException("Major incident not found with id " + incidentId));
    }

    private IncidentResponseRequestEntity findRequestOrThrow(Long incidentId, Long requestId) {
        IncidentResponseRequestEntity req = responseRequestRepository.findById(requestId)
                .orElseThrow(() -> new NoSuchElementException("Response request not found with id " + requestId));
        if (!req.getIncidentId().equals(incidentId)) {
            throw new IllegalArgumentException("Response request does not belong to incident " + incidentId);
        }
        return req;
    }

    private void emitTimelineEvent(Long incidentId, String incidentRef, String eventType, String summary,
                                  String actorId, String actorName, String actorRole) {
        MajorIncidentTimelineEventEntity event = MajorIncidentTimelineEventEntity.builder()
                .incidentId(incidentId)
                .incidentReference(incidentRef)
                .eventType(eventType)
                .eventSummary(summary)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        timelineEventRepository.save(event);
    }

    private DepartmentParticipationResponse mapParticipationToResponse(IncidentDepartmentParticipationEntity p) {
        return DepartmentParticipationResponse.builder()
                .id(p.getId())
                .incidentId(p.getIncidentId())
                .incidentReference(p.getIncidentReference())
                .departmentId(p.getDepartmentId())
                .departmentName(p.getDepartmentName())
                .coordinatorId(p.getCoordinatorId())
                .coordinatorName(p.getCoordinatorName())
                .coordinatorEmail(p.getCoordinatorEmail())
                .status(p.getStatus())
                .assignedResponsibilities(p.getAssignedResponsibilities())
                .requestedContribution(p.getRequestedContribution())
                .requestedById(p.getRequestedById())
                .requestedByName(p.getRequestedByName())
                .internalNotes(p.getInternalNotes())
                .requestedAt(p.getRequestedAt())
                .acknowledgedAt(p.getAcknowledgedAt())
                .completedAt(p.getCompletedAt())
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    private IncidentResponseRequestResponse mapRequestToResponse(IncidentResponseRequestEntity r, List<Long> prereqs, List<Long> dependents) {
        return IncidentResponseRequestResponse.builder()
                .id(r.getId())
                .requestReference(r.getRequestReference())
                .incidentId(r.getIncidentId())
                .incidentReference(r.getIncidentReference())
                .departmentParticipationId(r.getDepartmentParticipationId())
                .departmentName(r.getDepartmentName())
                .title(r.getTitle())
                .description(r.getDescription())
                .priority(r.getPriority())
                .status(r.getStatus())
                .requestingUserId(r.getRequestingUserId())
                .requestingUserName(r.getRequestingUserName())
                .assignedToId(r.getAssignedToId())
                .assignedToName(r.getAssignedToName())
                .assignedToEmail(r.getAssignedToEmail())
                .blockerReason(r.getBlockerReason())
                .responseSummary(r.getResponseSummary())
                .dueAt(r.getDueAt())
                .completedAt(r.getCompletedAt())
                .version(r.getVersion())
                .createdAt(r.getCreatedAt())
                .updatedAt(r.getUpdatedAt())
                .prerequisiteRequestIds(prereqs)
                .dependentRequestIds(dependents)
                .build();
    }

    private synchronized String generateResponseRequestReference() {
        int year = Year.now().getValue();
        long count = responseRequestRepository.count() + 1;
        return String.format("REQ-%d-%04d", year, count);
    }
}
