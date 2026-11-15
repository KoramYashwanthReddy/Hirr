package com.hyrrapp.modules.support.incident.communication.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.communication.dto.IncidentServiceStatusResponse;
import com.hyrrapp.modules.support.incident.communication.dto.UpdateServiceStatusRequest;
import com.hyrrapp.modules.support.incident.communication.entity.IncidentPublicationAuditRecordEntity;
import com.hyrrapp.modules.support.incident.communication.entity.IncidentServiceStatusEntity;
import com.hyrrapp.modules.support.incident.communication.repository.IncidentPublicationAuditRecordRepository;
import com.hyrrapp.modules.support.incident.communication.repository.IncidentServiceStatusRepository;
import com.hyrrapp.modules.support.incident.communication.service.IncidentServiceStatusService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class IncidentServiceStatusServiceImpl implements IncidentServiceStatusService {

    private final IncidentServiceStatusRepository serviceStatusRepository;
    private final IncidentPublicationAuditRecordRepository auditRecordRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional(readOnly = true)
    public List<IncidentServiceStatusResponse> getAllServiceStatuses(UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view service statuses");
        }
        return serviceStatusRepository.findAll().stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentServiceStatusResponse getServiceStatusByName(String serviceName, UserPrincipal principal) {
        if (!securityEvaluator.canViewIncidentCommunications(principal)) {
            throw new AccessDeniedException("User is not authorized to view service statuses");
        }
        IncidentServiceStatusEntity entity = serviceStatusRepository.findByServiceName(serviceName)
                .orElseThrow(() -> new NoSuchElementException("Service status not found for " + serviceName));
        return mapToResponse(entity);
    }

    @Override
    @Transactional
    public IncidentServiceStatusResponse updateServiceStatus(UpdateServiceStatusRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canManageServiceStatus(principal)) {
            throw new AccessDeniedException("User is not authorized to manage service status");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        Optional<IncidentServiceStatusEntity> existingOpt = serviceStatusRepository.findByServiceName(req.getServiceName());
        IncidentServiceStatusEntity entity;
        String prevStatus = "OPERATIONAL";

        if (existingOpt.isPresent()) {
            entity = existingOpt.get();
            prevStatus = entity.getCurrentStatus();
            entity.setCurrentStatus(req.getCurrentStatus());
            if (req.getStatusSummary() != null) entity.setStatusSummary(req.getStatusSummary());
            if (req.getIncidentId() != null) entity.setIncidentId(req.getIncidentId());
            if (req.getIncidentReference() != null) entity.setIncidentReference(req.getIncidentReference());
            if (req.getVisibility() != null) entity.setVisibility(req.getVisibility());
            entity.setLastReportedAt(LocalDateTime.now());
            entity.setReportedByUserId(actorId);
            entity.setReportedByName(actorName);
        } else {
            entity = IncidentServiceStatusEntity.builder()
                    .serviceName(req.getServiceName())
                    .serviceDisplayName(req.getServiceDisplayName() != null ? req.getServiceDisplayName() : req.getServiceName())
                    .currentStatus(req.getCurrentStatus())
                    .statusSummary(req.getStatusSummary())
                    .incidentId(req.getIncidentId())
                    .incidentReference(req.getIncidentReference())
                    .visibility(req.getVisibility() != null ? req.getVisibility() : "PUBLIC_STATUS")
                    .lastReportedAt(LocalDateTime.now())
                    .reportedByUserId(actorId)
                    .reportedByName(actorName)
                    .build();
        }

        IncidentServiceStatusEntity saved = serviceStatusRepository.save(entity);

        // Audit log
        IncidentPublicationAuditRecordEntity audit = IncidentPublicationAuditRecordEntity.builder()
                .incidentId(saved.getIncidentId())
                .actionType("SERVICE_STATUS_UPDATED")
                .description("Service " + saved.getServiceName() + " status transitioned from " + prevStatus + " to " + saved.getCurrentStatus())
                .previousState(prevStatus)
                .newState(saved.getCurrentStatus())
                .actorUserId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        auditRecordRepository.save(audit);

        return mapToResponse(saved);
    }

    private IncidentServiceStatusResponse mapToResponse(IncidentServiceStatusEntity e) {
        return IncidentServiceStatusResponse.builder()
                .id(e.getId())
                .incidentId(e.getIncidentId())
                .incidentReference(e.getIncidentReference())
                .serviceName(e.getServiceName())
                .serviceDisplayName(e.getServiceDisplayName())
                .currentStatus(e.getCurrentStatus())
                .statusSummary(e.getStatusSummary())
                .visibility(e.getVisibility())
                .lastReportedAt(e.getLastReportedAt())
                .reportedByUserId(e.getReportedByUserId())
                .reportedByName(e.getReportedByName())
                .communicationId(e.getCommunicationId())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private String getActorId(UserPrincipal principal) {
        return principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
    }

    private String getActorName(UserPrincipal principal) {
        if (principal == null) return "System";
        String name = ((principal.getFirstName() != null ? principal.getFirstName() : "") + " " +
                (principal.getLastName() != null ? principal.getLastName() : "")).trim();
        return name.isEmpty() ? principal.getUsername() : name;
    }

    private String getActorRole(UserPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null || principal.getAuthorities().isEmpty()) {
            return "ROLE_SUPPORT_AGENT";
        }
        return principal.getAuthorities().iterator().next().getAuthority();
    }
}

