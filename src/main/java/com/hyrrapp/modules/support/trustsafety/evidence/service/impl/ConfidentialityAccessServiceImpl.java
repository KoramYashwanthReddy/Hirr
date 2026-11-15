package com.hyrrapp.modules.support.trustsafety.evidence.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.AccessGrantResponse;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.CreateAccessGrantRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.dto.RevokeAccessGrantRequest;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyAccessGrantEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEvidenceItemEntity;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.TrustSafetyAccessGrantRepository;
import com.hyrrapp.modules.support.trustsafety.evidence.repository.TrustSafetyEvidenceItemRepository;
import com.hyrrapp.modules.support.trustsafety.evidence.service.ConfidentialityAccessService;
import com.hyrrapp.modules.support.trustsafety.repository.TrustSafetyInvestigationRepository;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyAuditService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConfidentialityAccessServiceImpl implements ConfidentialityAccessService {

    private final TrustSafetyAccessGrantRepository accessGrantRepository;
    private final TrustSafetyInvestigationRepository investigationRepository;
    private final TrustSafetyEvidenceItemRepository evidenceItemRepository;
    private final TrustSafetyAuditService auditService;
    private final SupportSecurityEvaluator securityEvaluator;

    private static final AtomicLong GRANT_COUNTER = new AtomicLong(100);

    @Override
    @Transactional
    public AccessGrantResponse createAccessGrant(Long investigationId, CreateAccessGrantRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageAccessGrants()) {
            throw new AccessDeniedException("Access denied: only Trust & Safety managers or administrators can issue access grants");
        }

        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        // Self-grant prevention
        if (principal != null && principal.getId() != null && principal.getId().equals(request.getGrantedToUserId())) {
            throw new AccessDeniedException("Security violation: actors cannot grant themselves elevated investigation access");
        }

        String evidenceRef = null;
        if (request.getEvidenceId() != null) {
            TrustSafetyEvidenceItemEntity item = evidenceItemRepository.findById(request.getEvidenceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Evidence not found with id: " + request.getEvidenceId()));
            evidenceRef = item.getEvidenceReference();
        }

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Manager";

        String grantRef = generateGrantReference();
        int hours = (request.getDurationHours() != null && request.getDurationHours() > 0) ? request.getDurationHours() : 72;
        LocalDateTime expiresAt = LocalDateTime.now().plusHours(hours);

        TrustSafetyAccessGrantEntity entity = TrustSafetyAccessGrantEntity.builder()
                .grantReference(grantRef)
                .investigationId(investigation.getId())
                .investigationReference(investigation.getInvestigationReference())
                .evidenceId(request.getEvidenceId())
                .evidenceReference(evidenceRef)
                .grantedToUserId(request.getGrantedToUserId())
                .grantedToEmail(request.getGrantedToEmail())
                .permittedOperations(request.getPermittedOperations() != null ? request.getPermittedOperations() : "VIEW_METADATA")
                .justification(request.getJustification())
                .grantedById(actorId)
                .grantedByName(actorName)
                .expiresAt(expiresAt)
                .isRevoked(false)
                .createdAt(LocalDateTime.now())
                .build();

        TrustSafetyAccessGrantEntity saved = accessGrantRepository.save(entity);

        auditService.recordAuditEvent(
                investigation.getId(),
                investigation.getInvestigationReference(),
                "ACCESS_GRANT_ISSUED",
                null,
                "ACTIVE",
                actorId,
                actorName,
                "Issued access grant " + saved.getGrantReference() + " to user " + saved.getGrantedToEmail(),
                String.format("{\"grantId\":%d,\"ops\":\"%s\",\"expiresAt\":\"%s\"}", saved.getId(), saved.getPermittedOperations(), saved.getExpiresAt())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccessGrantResponse> getGrantsByInvestigationId(Long investigationId, UserPrincipal principal) {
        TrustSafetyInvestigationEntity investigation = investigationRepository.findById(investigationId)
                .orElseThrow(() -> new ResourceNotFoundException("Investigation not found with id: " + investigationId));

        if (!securityEvaluator.canViewEvidence(investigation.getId(), "STANDARD_INTERNAL")) {
            throw new AccessDeniedException("Access denied: cannot view access grants for investigation");
        }

        return accessGrantRepository.findByInvestigationId(investigationId).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AccessGrantResponse revokeAccessGrant(Long grantId, RevokeAccessGrantRequest request, UserPrincipal principal) {
        if (!securityEvaluator.canManageAccessGrants()) {
            throw new AccessDeniedException("Access denied: only Trust & Safety managers or administrators can revoke access grants");
        }

        TrustSafetyAccessGrantEntity grant = accessGrantRepository.findById(grantId)
                .orElseThrow(() -> new ResourceNotFoundException("Access grant not found with id: " + grantId));

        String actorId = principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "Manager";

        grant.setIsRevoked(true);
        grant.setRevokedById(actorId);
        grant.setRevokedByName(actorName);
        grant.setRevokedAt(LocalDateTime.now());
        grant.setRevocationReason(request != null ? request.getReason() : "Revoked by manager");

        TrustSafetyAccessGrantEntity saved = accessGrantRepository.save(grant);

        auditService.recordAuditEvent(
                saved.getInvestigationId(),
                saved.getInvestigationReference(),
                "ACCESS_GRANT_REVOKED",
                "ACTIVE",
                "REVOKED",
                actorId,
                actorName,
                "Revoked access grant " + saved.getGrantReference() + " for " + saved.getGrantedToEmail(),
                String.format("{\"grantId\":%d,\"reason\":\"%s\"}", saved.getId(), saved.getRevocationReason())
        );

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveGrant(Long investigationId, Long evidenceId, Long userId, String operation) {
        if (userId == null) return false;

        // Check investigation-level grants
        List<TrustSafetyAccessGrantEntity> grants = accessGrantRepository.findByInvestigationIdAndGrantedToUserIdAndIsRevokedFalse(investigationId, userId);
        LocalDateTime now = LocalDateTime.now();

        for (TrustSafetyAccessGrantEntity grant : grants) {
            if (grant.isActive()) {
                // If specific evidence grant, check matching evidenceId
                if (grant.getEvidenceId() != null && evidenceId != null && !grant.getEvidenceId().equals(evidenceId)) {
                    continue;
                }
                String ops = grant.getPermittedOperations();
                if ("ALL_PERMITTED".equalsIgnoreCase(ops) || ops.contains(operation)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String generateGrantReference() {
        int year = LocalDateTime.now().getYear();
        return String.format("GRNT-%d-%04d", year, GRANT_COUNTER.incrementAndGet());
    }

    private AccessGrantResponse mapToResponse(TrustSafetyAccessGrantEntity g) {
        return AccessGrantResponse.builder()
                .id(g.getId())
                .grantReference(g.getGrantReference())
                .investigationId(g.getInvestigationId())
                .investigationReference(g.getInvestigationReference())
                .evidenceId(g.getEvidenceId())
                .evidenceReference(g.getEvidenceReference())
                .grantedToUserId(g.getGrantedToUserId())
                .grantedToEmail(g.getGrantedToEmail())
                .permittedOperations(g.getPermittedOperations())
                .justification(g.getJustification())
                .grantedById(g.getGrantedById())
                .grantedByName(g.getGrantedByName())
                .expiresAt(g.getExpiresAt())
                .isRevoked(g.getIsRevoked())
                .revokedById(g.getRevokedById())
                .revokedByName(g.getRevokedByName())
                .revokedAt(g.getRevokedAt())
                .revocationReason(g.getRevocationReason())
                .isActive(g.isActive())
                .createdAt(g.getCreatedAt())
                .build();
    }
}

