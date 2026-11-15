package com.hyrrapp.modules.support.incident.impact.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.entity.MajorIncidentTimelineEventEntity;
import com.hyrrapp.modules.support.incident.impact.dto.*;
import com.hyrrapp.modules.support.incident.impact.entity.*;
import com.hyrrapp.modules.support.incident.impact.repository.*;
import com.hyrrapp.modules.support.incident.impact.service.CustomerImpactAssessmentService;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentTimelineEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerImpactAssessmentServiceImpl implements CustomerImpactAssessmentService {

    private final MajorIncidentRepository incidentRepository;
    private final IncidentImpactAssessmentRepository assessmentRepository;
    private final IncidentImpactDimensionRepository dimensionRepository;
    private final IncidentAffectedCompanyRepository affectedCompanyRepository;
    private final IncidentImpactEvidenceRepository evidenceRepository;
    private final IncidentAssessmentHistoryRepository historyRepository;
    private final IncidentDepartmentParticipationRepository participationRepository;
    private final IncidentResponseRequestRepository responseRequestRepository;
    private final MajorIncidentTimelineEventRepository timelineEventRepository;
    private final CompanyRepository companyRepository;
    private final SupportSecurityEvaluator securityEvaluator;

    @Override
    @Transactional
    public ImpactAssessmentResponse createAssessment(Long incidentId, CreateImpactAssessmentRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canCreateImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to create impact assessment");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);

        if (assessmentRepository.existsByIncidentId(incidentId)) {
            throw new IllegalStateException("An impact assessment already exists for incident " + incident.getIncidentReference());
        }

        if (req.getConfirmedUserCount() != null && req.getConfirmedUserCount() < 0) {
            throw new IllegalArgumentException("Confirmed user count cannot be negative");
        }
        if (req.getEstimatedUserCount() != null && req.getEstimatedUserCount() < 0) {
            throw new IllegalArgumentException("Estimated user count cannot be negative");
        }

        String ref = generateAssessmentReference();
        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorEmail = principal != null && principal.getEmail() != null ? principal.getEmail() : "system@hyrrapp.com";
        String actorRole = getActorRole(principal);

        IncidentImpactAssessmentEntity entity = IncidentImpactAssessmentEntity.builder()
                .assessmentReference(ref)
                .incidentId(incident.getId())
                .incidentReference(incident.getIncidentReference())
                .status("PRELIMINARY")
                .confidenceLevel(req.getConfidenceLevel() != null ? req.getConfidenceLevel() : "MEDIUM")
                .confirmedUserCount(req.getConfirmedUserCount() != null ? req.getConfirmedUserCount() : 0L)
                .estimatedUserCount(req.getEstimatedUserCount() != null ? req.getEstimatedUserCount() : 0L)
                .countEstimationMethod(req.getCountEstimationMethod())
                .isUserCountUnknown(Boolean.TRUE.equals(req.getIsUserCountUnknown()))
                .assessmentSummary(req.getSummary())
                .limitationsNotes(req.getLimitationsNotes())
                .assessorId(actorId)
                .assessorName(actorName)
                .assessorEmail(actorEmail)
                .assessorRole(actorRole)
                .version(0L)
                .build();

        IncidentImpactAssessmentEntity saved = assessmentRepository.save(entity);

        // Record history
        recordHistory(saved.getId(), "ASSESSMENT_CREATED", null, saved.getStatus(),
                "Initial impact assessment created with confidence " + saved.getConfidenceLevel(),
                actorId, actorName, actorRole);

        // Emit timeline event
        emitTimelineEvent(incident.getId(), incident.getIncidentReference(), "IMPACT_ASSESSMENT_CREATED",
                "Customer impact assessment " + saved.getAssessmentReference() + " created (Status: " + saved.getStatus() + ")",
                actorId, actorName, actorRole);

        return mapToResponse(saved, List.of(), List.of(), List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public ImpactAssessmentResponse getAssessmentByIncidentId(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to view impact assessment");
        }

        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);
        IncidentImpactAssessmentEntity assessment = assessmentRepository.findByIncidentId(incident.getId())
                .orElseThrow(() -> new NoSuchElementException("No impact assessment found for incident " + incident.getIncidentReference()));

        List<IncidentImpactDimensionEntity> dims = dimensionRepository.findByAssessmentIdOrderByCreatedAtAsc(assessment.getId());
        List<IncidentAffectedCompanyEntity> comps = affectedCompanyRepository.findByAssessmentIdAndIsRemovedFalseOrderByCreatedAtAsc(assessment.getId());
        List<IncidentImpactEvidenceEntity> evs = evidenceRepository.findByAssessmentIdOrderByCreatedAtAsc(assessment.getId());

        return mapToResponse(assessment, dims, comps, evs);
    }

    @Override
    @Transactional
    public ImpactAssessmentResponse updateAssessment(Long incidentId, UpdateImpactAssessmentRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to update impact assessment");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);

        if (req.getExpectedVersion() != null && !req.getExpectedVersion().equals(assessment.getVersion())) {
            throw new IllegalStateException("Assessment has been updated by another user. Expected version: "
                    + req.getExpectedVersion() + ", current version: " + assessment.getVersion());
        }

        if (req.getConfirmedUserCount() != null && req.getConfirmedUserCount() < 0) {
            throw new IllegalArgumentException("Confirmed user count cannot be negative");
        }
        if (req.getEstimatedUserCount() != null && req.getEstimatedUserCount() < 0) {
            throw new IllegalArgumentException("Estimated user count cannot be negative");
        }

        if (req.getSummary() != null && !req.getSummary().isBlank()) {
            assessment.setAssessmentSummary(req.getSummary());
        }
        if (req.getConfidenceLevel() != null) {
            assessment.setConfidenceLevel(req.getConfidenceLevel());
        }
        if (req.getConfirmedUserCount() != null) {
            assessment.setConfirmedUserCount(req.getConfirmedUserCount());
        }
        if (req.getEstimatedUserCount() != null) {
            assessment.setEstimatedUserCount(req.getEstimatedUserCount());
        }
        if (req.getCountEstimationMethod() != null) {
            assessment.setCountEstimationMethod(req.getCountEstimationMethod());
        }
        if (req.getIsUserCountUnknown() != null) {
            assessment.setIsUserCountUnknown(req.getIsUserCountUnknown());
        }
        if (req.getLimitationsNotes() != null) {
            assessment.setLimitationsNotes(req.getLimitationsNotes());
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentImpactAssessmentEntity updated = assessmentRepository.save(assessment);

        recordHistory(updated.getId(), "ASSESSMENT_UPDATED", updated.getStatus(), updated.getStatus(),
                "Impact assessment details and user estimates updated", actorId, actorName, actorRole);

        List<IncidentImpactDimensionEntity> dims = dimensionRepository.findByAssessmentIdOrderByCreatedAtAsc(updated.getId());
        List<IncidentAffectedCompanyEntity> comps = affectedCompanyRepository.findByAssessmentIdAndIsRemovedFalseOrderByCreatedAtAsc(updated.getId());
        List<IncidentImpactEvidenceEntity> evs = evidenceRepository.findByAssessmentIdOrderByCreatedAtAsc(updated.getId());

        return mapToResponse(updated, dims, comps, evs);
    }

    @Override
    @Transactional
    public ImpactDimensionResponse addDimension(Long incidentId, AddImpactDimensionRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to add impact dimensions");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);

        IncidentImpactDimensionEntity entity = IncidentImpactDimensionEntity.builder()
                .assessmentId(assessment.getId())
                .dimensionType(req.getDimensionType())
                .scopeName(req.getScopeName())
                .impactLevel(req.getImpactLevel() != null ? req.getImpactLevel() : "PROBABLE")
                .description(req.getDescription())
                .severityImpact(req.getSeverityImpact() != null ? req.getSeverityImpact() : "MODERATE")
                .build();

        IncidentImpactDimensionEntity saved = dimensionRepository.save(entity);

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        recordHistory(assessment.getId(), "DIMENSION_ADDED", assessment.getStatus(), assessment.getStatus(),
                "Added dimension [" + saved.getDimensionType() + ": " + saved.getScopeName() + "] with level " + saved.getImpactLevel(),
                actorId, actorName, actorRole);

        return mapDimensionToResponse(saved);
    }

    @Override
    @Transactional
    public void removeDimension(Long incidentId, Long dimensionId, UserPrincipal principal) {
        if (!securityEvaluator.canUpdateImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to remove impact dimensions");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);
        IncidentImpactDimensionEntity dim = dimensionRepository.findById(dimensionId)
                .orElseThrow(() -> new NoSuchElementException("Dimension not found with id " + dimensionId));

        if (!dim.getAssessmentId().equals(assessment.getId())) {
            throw new IllegalArgumentException("Dimension does not belong to the assessment for incident " + incidentId);
        }

        dimensionRepository.delete(dim);

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        recordHistory(assessment.getId(), "DIMENSION_REMOVED", assessment.getStatus(), assessment.getStatus(),
                "Removed dimension [" + dim.getDimensionType() + ": " + dim.getScopeName() + "]",
                actorId, actorName, actorRole);
    }

    @Override
    @Transactional
    public AffectedCompanyResponse associateCompany(Long incidentId, AssociateAffectedCompanyRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canAssociateAffectedCompany(incidentId)) {
            throw new AccessDeniedException("User is not authorized to associate companies to impact assessment");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);

        Company company = companyRepository.findById(req.getCompanyId())
                .orElseThrow(() -> new NoSuchElementException("Company not found with id " + req.getCompanyId()));

        // Check if already active
        affectedCompanyRepository.findByAssessmentIdAndCompanyIdAndIsRemovedFalse(assessment.getId(), company.getId())
                .ifPresent(existing -> {
                    throw new IllegalStateException("Company " + company.getName() + " is already actively associated with this impact assessment");
                });

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentAffectedCompanyEntity entity = IncidentAffectedCompanyEntity.builder()
                .assessmentId(assessment.getId())
                .companyId(company.getId())
                .companyName(company.getName())
                .associationStatus(req.getAssociationStatus() != null ? req.getAssociationStatus() : "PROVISIONAL")
                .inclusionBasis(req.getInclusionBasis())
                .assessmentSource(req.getAssessmentSource() != null ? req.getAssessmentSource() : "INTERNAL_TELEMETRY")
                .isRemoved(false)
                .createdById(actorId)
                .createdByName(actorName)
                .build();

        IncidentAffectedCompanyEntity saved = affectedCompanyRepository.save(entity);

        recordHistory(assessment.getId(), "COMPANY_ASSOCIATED", assessment.getStatus(), assessment.getStatus(),
                "Associated company " + company.getName() + " (Status: " + saved.getAssociationStatus() + ")",
                actorId, actorName, actorRole);

        emitTimelineEvent(assessment.getIncidentId(), assessment.getIncidentReference(), "IMPACT_COMPANY_ASSOCIATED",
                "Affected company associated: " + company.getName() + " (" + saved.getAssociationStatus() + ")",
                actorId, actorName, actorRole);

        return mapCompanyToResponse(saved);
    }

    @Override
    @Transactional
    public void removeCompany(Long incidentId, Long companyAssociationId, RemoveAffectedCompanyRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canAssociateAffectedCompany(incidentId)) {
            throw new AccessDeniedException("User is not authorized to remove company impact association");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);
        IncidentAffectedCompanyEntity association = affectedCompanyRepository.findById(companyAssociationId)
                .orElseThrow(() -> new NoSuchElementException("Company association not found with id " + companyAssociationId));

        if (!association.getAssessmentId().equals(assessment.getId())) {
            throw new IllegalArgumentException("Company association does not belong to this assessment");
        }

        if (req.getRemovalReason() == null || req.getRemovalReason().isBlank()) {
            throw new IllegalArgumentException("Removal reason is required to disassociate a company from impact assessment");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        association.setIsRemoved(true);
        association.setRemovalReason(req.getRemovalReason());
        association.setRemovedById(actorId);
        association.setRemovedByName(actorName);
        association.setRemovedAt(LocalDateTime.now());

        affectedCompanyRepository.save(association);

        recordHistory(assessment.getId(), "COMPANY_REMOVED", assessment.getStatus(), assessment.getStatus(),
                "Disassociated company " + association.getCompanyName() + ". Reason: " + req.getRemovalReason(),
                actorId, actorName, actorRole);

        emitTimelineEvent(assessment.getIncidentId(), assessment.getIncidentReference(), "IMPACT_COMPANY_REMOVED",
                "Affected company removed: " + association.getCompanyName() + ". Reason: " + req.getRemovalReason(),
                actorId, actorName, actorRole);
    }

    @Override
    @Transactional
    public ImpactEvidenceResponse attachEvidence(Long incidentId, AttachImpactEvidenceRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canAttachImpactEvidence(incidentId)) {
            throw new AccessDeniedException("User is not authorized to attach impact evidence");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentImpactEvidenceEntity entity = IncidentImpactEvidenceEntity.builder()
                .assessmentId(assessment.getId())
                .evidenceType(req.getEvidenceType())
                .evidenceReference(req.getEvidenceReference())
                .description(req.getDescription())
                .verificationStatus("UNVERIFIED")
                .createdById(actorId)
                .createdByName(actorName)
                .build();

        IncidentImpactEvidenceEntity saved = evidenceRepository.save(entity);

        recordHistory(assessment.getId(), "EVIDENCE_ATTACHED", assessment.getStatus(), assessment.getStatus(),
                "Attached evidence [" + saved.getEvidenceType() + ": " + saved.getEvidenceReference() + "]",
                actorId, actorName, actorRole);

        return mapEvidenceToResponse(saved);
    }

    @Override
    @Transactional
    public ImpactAssessmentResponse verifyAssessment(Long incidentId, VerifyImpactAssessmentRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canVerifyImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to verify impact assessment");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);

        if (req.getExpectedVersion() != null && !req.getExpectedVersion().equals(assessment.getVersion())) {
            throw new IllegalStateException("Assessment version conflict. Expected: "
                    + req.getExpectedVersion() + ", current: " + assessment.getVersion());
        }

        long dimCount = dimensionRepository.countByAssessmentId(assessment.getId());
        long compCount = affectedCompanyRepository.countByAssessmentIdAndIsRemovedFalse(assessment.getId());
        if (dimCount == 0 && compCount == 0 && (assessment.getAssessmentSummary() == null || assessment.getAssessmentSummary().isBlank())) {
            throw new IllegalStateException("Cannot verify impact assessment without any impact dimensions, affected companies, or comprehensive summary");
        }

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        String prevStatus = assessment.getStatus();
        assessment.setStatus("VERIFIED");
        assessment.setConfidenceLevel(req.getConfidenceLevel() != null ? req.getConfidenceLevel() : "CONFIRMED");
        assessment.setVerifiedById(actorId);
        assessment.setVerifiedByName(actorName);
        assessment.setVerifiedAt(LocalDateTime.now());

        IncidentImpactAssessmentEntity saved = assessmentRepository.save(assessment);

        recordHistory(saved.getId(), "ASSESSMENT_VERIFIED", prevStatus, "VERIFIED",
                "Impact assessment verified by " + actorName + (req.getVerificationNotes() != null ? ". Notes: " + req.getVerificationNotes() : ""),
                actorId, actorName, actorRole);

        emitTimelineEvent(assessment.getIncidentId(), assessment.getIncidentReference(), "IMPACT_ASSESSMENT_VERIFIED",
                "Customer impact assessment " + saved.getAssessmentReference() + " verified by " + actorName,
                actorId, actorName, actorRole);

        List<IncidentImpactDimensionEntity> dims = dimensionRepository.findByAssessmentIdOrderByCreatedAtAsc(saved.getId());
        List<IncidentAffectedCompanyEntity> comps = affectedCompanyRepository.findByAssessmentIdAndIsRemovedFalseOrderByCreatedAtAsc(saved.getId());
        List<IncidentImpactEvidenceEntity> evs = evidenceRepository.findByAssessmentIdOrderByCreatedAtAsc(saved.getId());

        return mapToResponse(saved, dims, comps, evs);
    }

    @Override
    @Transactional
    public ImpactAssessmentResponse reopenAssessment(Long incidentId, ReopenImpactAssessmentRequest req, UserPrincipal principal) {
        if (!securityEvaluator.canReopenImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to reopen impact assessment");
        }

        if (req.getReassessmentReason() == null || req.getReassessmentReason().isBlank()) {
            throw new IllegalArgumentException("Reassessment reason is required to reopen an impact assessment");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);

        if (req.getExpectedVersion() != null && !req.getExpectedVersion().equals(assessment.getVersion())) {
            throw new IllegalStateException("Assessment version conflict. Expected: "
                    + req.getExpectedVersion() + ", current: " + assessment.getVersion());
        }

        String prevStatus = assessment.getStatus();
        assessment.setStatus("REQUIRES_REASSESSMENT");
        assessment.setReassessmentReason(req.getReassessmentReason());

        String actorId = getActorId(principal);
        String actorName = getActorName(principal);
        String actorRole = getActorRole(principal);

        IncidentImpactAssessmentEntity saved = assessmentRepository.save(assessment);

        recordHistory(saved.getId(), "ASSESSMENT_REOPENED", prevStatus, "REQUIRES_REASSESSMENT",
                "Assessment reopened for reassessment. Reason: " + req.getReassessmentReason(),
                actorId, actorName, actorRole);

        emitTimelineEvent(assessment.getIncidentId(), assessment.getIncidentReference(), "IMPACT_ASSESSMENT_REOPENED",
                "Customer impact assessment reopened for reassessment. Reason: " + req.getReassessmentReason(),
                actorId, actorName, actorRole);

        List<IncidentImpactDimensionEntity> dims = dimensionRepository.findByAssessmentIdOrderByCreatedAtAsc(saved.getId());
        List<IncidentAffectedCompanyEntity> comps = affectedCompanyRepository.findByAssessmentIdAndIsRemovedFalseOrderByCreatedAtAsc(saved.getId());
        List<IncidentImpactEvidenceEntity> evs = evidenceRepository.findByAssessmentIdOrderByCreatedAtAsc(saved.getId());

        return mapToResponse(saved, dims, comps, evs);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssessmentHistoryResponse> getAssessmentHistory(Long incidentId, UserPrincipal principal) {
        if (!securityEvaluator.canViewImpactAssessment(incidentId)) {
            throw new AccessDeniedException("User is not authorized to view impact assessment history");
        }

        IncidentImpactAssessmentEntity assessment = findAssessmentOrThrow(incidentId);
        return historyRepository.findByAssessmentIdOrderByCreatedAtDesc(assessment.getId()).stream()
                .map(this::mapHistoryToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ImpactDashboardMetricsResponse getImpactDashboardMetrics(UserPrincipal principal) {
        if (!securityEvaluator.canViewMajorIncidents()) {
            throw new AccessDeniedException("User is not authorized to view major incident metrics");
        }

        long totalIncidents = incidentRepository.count();
        long totalAssessments = assessmentRepository.count();
        long noAssessment = Math.max(0, totalIncidents - totalAssessments);

        long preliminary = assessmentRepository.countPreliminary();
        long verified = assessmentRepository.countByStatus("VERIFIED");
        long requiresReassessment = assessmentRepository.countRequiringReassessment();
        long unknownCounts = assessmentRepository.countByIsUserCountUnknownTrue();

        long unackRequests = participationRepository.countUnacknowledgedOverall();
        long blockedRequests = responseRequestRepository.countBlockedOverall();
        long overdueRequests = responseRequestRepository.countOverdueOverall(LocalDateTime.now());

        return ImpactDashboardMetricsResponse.builder()
                .totalIncidents(totalIncidents)
                .incidentsWithoutAssessment(noAssessment)
                .preliminaryAssessments(preliminary)
                .verifiedAssessments(verified)
                .requiringReassessment(requiresReassessment)
                .unknownOrUncertainImpactAssessments(unknownCounts)
                .unacknowledgedDepartmentRequests(unackRequests)
                .blockedResponseRequests(blockedRequests)
                .overdueResponseRequests(overdueRequests)
                .build();
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private String getActorId(UserPrincipal principal) {
        return principal != null && principal.getId() != null ? String.valueOf(principal.getId()) : "SYSTEM";
    }

    private String getActorName(UserPrincipal principal) {
        if (principal == null) return "System Assessor";
        String first = principal.getFirstName() != null ? principal.getFirstName() : "";
        String last = principal.getLastName() != null ? principal.getLastName() : "";
        String full = (first + " " + last).trim();
        if (!full.isEmpty()) return full;
        return principal.getUsername() != null ? principal.getUsername() : "System Assessor";
    }

    private String getActorRole(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null && !principal.getAuthorities().isEmpty()
                ? principal.getAuthorities().iterator().next().getAuthority()
                : "ROLE_SUPPORT_MANAGER";
    }

    private MajorIncidentEntity findIncidentOrThrow(Long incidentId) {
        return incidentRepository.findById(incidentId)
                .orElseThrow(() -> new NoSuchElementException("Major incident not found with id " + incidentId));
    }

    private IncidentImpactAssessmentEntity findAssessmentOrThrow(Long incidentId) {
        MajorIncidentEntity incident = findIncidentOrThrow(incidentId);
        return assessmentRepository.findByIncidentId(incident.getId())
                .orElseThrow(() -> new NoSuchElementException("No impact assessment found for incident " + incident.getIncidentReference()));
    }

    private synchronized String generateAssessmentReference() {
        int year = Year.now().getValue();
        long count = assessmentRepository.count() + 1;
        return String.format("IMP-%d-%04d", year, count);
    }

    private void recordHistory(Long assessmentId, String action, String prevStatus, String newStatus,
                               String summary, String actorId, String actorName, String actorRole) {
        IncidentAssessmentHistoryEntity history = IncidentAssessmentHistoryEntity.builder()
                .assessmentId(assessmentId)
                .actionType(action)
                .previousStatus(prevStatus)
                .newStatus(newStatus)
                .changeSummary(summary)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .build();
        historyRepository.save(history);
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

    private ImpactAssessmentResponse mapToResponse(IncidentImpactAssessmentEntity e,
                                                   List<IncidentImpactDimensionEntity> dims,
                                                   List<IncidentAffectedCompanyEntity> comps,
                                                   List<IncidentImpactEvidenceEntity> evs) {
        return ImpactAssessmentResponse.builder()
                .id(e.getId())
                .assessmentReference(e.getAssessmentReference())
                .incidentId(e.getIncidentId())
                .incidentReference(e.getIncidentReference())
                .status(e.getStatus())
                .confidenceLevel(e.getConfidenceLevel())
                .confirmedUserCount(e.getConfirmedUserCount())
                .estimatedUserCount(e.getEstimatedUserCount())
                .countEstimationMethod(e.getCountEstimationMethod())
                .isUserCountUnknown(e.getIsUserCountUnknown())
                .assessmentSummary(e.getAssessmentSummary())
                .limitationsNotes(e.getLimitationsNotes())
                .reassessmentReason(e.getReassessmentReason())
                .assessorId(e.getAssessorId())
                .assessorName(e.getAssessorName())
                .assessorEmail(e.getAssessorEmail())
                .assessorRole(e.getAssessorRole())
                .verifiedById(e.getVerifiedById())
                .verifiedByName(e.getVerifiedByName())
                .verifiedAt(e.getVerifiedAt())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .dimensions(dims.stream().map(this::mapDimensionToResponse).collect(Collectors.toList()))
                .affectedCompanies(comps.stream().map(this::mapCompanyToResponse).collect(Collectors.toList()))
                .evidenceReferences(evs.stream().map(this::mapEvidenceToResponse).collect(Collectors.toList()))
                .build();
    }

    private ImpactDimensionResponse mapDimensionToResponse(IncidentImpactDimensionEntity d) {
        return ImpactDimensionResponse.builder()
                .id(d.getId())
                .assessmentId(d.getAssessmentId())
                .dimensionType(d.getDimensionType())
                .scopeName(d.getScopeName())
                .impactLevel(d.getImpactLevel())
                .description(d.getDescription())
                .severityImpact(d.getSeverityImpact())
                .createdAt(d.getCreatedAt())
                .build();
    }

    private AffectedCompanyResponse mapCompanyToResponse(IncidentAffectedCompanyEntity c) {
        return AffectedCompanyResponse.builder()
                .id(c.getId())
                .assessmentId(c.getAssessmentId())
                .companyId(c.getCompanyId())
                .companyName(c.getCompanyName())
                .associationStatus(c.getAssociationStatus())
                .inclusionBasis(c.getInclusionBasis())
                .assessmentSource(c.getAssessmentSource())
                .isRemoved(c.getIsRemoved())
                .removalReason(c.getRemovalReason())
                .removedById(c.getRemovedById())
                .removedByName(c.getRemovedByName())
                .removedAt(c.getRemovedAt())
                .createdById(c.getCreatedById())
                .createdByName(c.getCreatedByName())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .build();
    }

    private ImpactEvidenceResponse mapEvidenceToResponse(IncidentImpactEvidenceEntity e) {
        return ImpactEvidenceResponse.builder()
                .id(e.getId())
                .assessmentId(e.getAssessmentId())
                .evidenceType(e.getEvidenceType())
                .evidenceReference(e.getEvidenceReference())
                .description(e.getDescription())
                .verificationStatus(e.getVerificationStatus())
                .verifiedById(e.getVerifiedById())
                .verifiedAt(e.getVerifiedAt())
                .createdById(e.getCreatedById())
                .createdByName(e.getCreatedByName())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private AssessmentHistoryResponse mapHistoryToResponse(IncidentAssessmentHistoryEntity h) {
        return AssessmentHistoryResponse.builder()
                .id(h.getId())
                .assessmentId(h.getAssessmentId())
                .actionType(h.getActionType())
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .changeSummary(h.getChangeSummary())
                .actorId(h.getActorId())
                .actorName(h.getActorName())
                .actorRole(h.getActorRole())
                .createdAt(h.getCreatedAt())
                .build();
    }
}
