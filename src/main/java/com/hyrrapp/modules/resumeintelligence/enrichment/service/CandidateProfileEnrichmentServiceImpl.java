package com.hyrrapp.modules.resumeintelligence.enrichment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.*;
import com.hyrrapp.modules.candidate.service.CandidateProfileService;
import com.hyrrapp.modules.resumeintelligence.enrichment.dto.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.engine.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.entity.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.*;
import com.hyrrapp.modules.resumeintelligence.enrichment.repository.*;
import com.hyrrapp.modules.resumeintelligence.review.dto.StagedProfileData;
import com.hyrrapp.modules.resumeintelligence.review.entity.ResumeExtractionStagingEntity;
import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import com.hyrrapp.modules.resumeintelligence.review.repository.ResumeExtractionStagingRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CandidateProfileEnrichmentServiceImpl implements CandidateProfileEnrichmentService {

    private static final Logger log = LoggerFactory.getLogger(CandidateProfileEnrichmentServiceImpl.class);

    private final UserRepository userRepository;
    private final ResumeExtractionStagingRepository stagingRepository;
    private final CandidateProfileService candidateProfileService;
    private final ProfileEnrichmentPolicyEngine policyEngine;

    private final ProfileEnrichmentOperationRepository operationRepository;
    private final ProfileEnrichmentFieldChangeRepository fieldChangeRepository;
    private final ProfileEnrichmentConflictRepository conflictRepository;
    private final ProfileEnrichmentAuditEventRepository auditEventRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public ProfileEnrichmentOperationDto triggerEnrichment(UserPrincipal principal, TriggerEnrichmentRequest request) {
        if (principal == null) {
            throw new BadRequestException("Authenticated user principal is required");
        }
        if (request == null || request.getStagingId() == null) {
            throw new BadRequestException("Staging ID is required to trigger enrichment");
        }

        User candidate = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + principal.getId()));

        ResumeExtractionStagingEntity staging = stagingRepository.findById(request.getStagingId())
                .orElseThrow(() -> new ResourceNotFoundException("Resume staging record not found with id: " + request.getStagingId()));

        if (!staging.getCandidate().getId().equals(candidate.getId())) {
            throw new BadRequestException("Access denied: You do not own this resume staging record");
        }

        if (staging.getStatus() != ReviewWorkflowStatus.APPROVED) {
            throw new BadRequestException("Cannot enrich profile: Resume staging record status must be APPROVED, but is " + staging.getStatus());
        }

        // Idempotency check
        String idempotencyKey = "enr_stg_" + staging.getId() + "_rev_" + staging.getRevisionNumber();
        Optional<ProfileEnrichmentOperationEntity> existingOp = operationRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOp.isPresent()) {
            ProfileEnrichmentOperationEntity op = existingOp.get();
            if (op.getStatus() == EnrichmentOperationStatus.COMPLETED || op.getStatus() == EnrichmentOperationStatus.COMPLETED_WITH_CONFLICTS) {
                log.info("Idempotent hit for enrichment operation key {}. Returning existing record.", idempotencyKey);
                return mapOperationToDto(op);
            }
        }

        String enrichmentKey = "ENR-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();

        ProfileEnrichmentOperationEntity operation = ProfileEnrichmentOperationEntity.builder()
                .enrichmentKey(enrichmentKey)
                .idempotencyKey(idempotencyKey)
                .candidate(candidate)
                .staging(staging)
                .resumeVersion(staging.getResumeVersion())
                .document(staging.getDocument())
                .status(EnrichmentOperationStatus.PROCESSING)
                .startedAt(LocalDateTime.now())
                .build();

        operation = operationRepository.save(operation);

        recordAudit(operation, candidate, candidate, EnrichmentAuditAction.ENRICHMENT_INITIATED, null,
                "Enrichment process started for staging ID: " + staging.getId() + " revision " + staging.getRevisionNumber());

        try {
            CandidateProfileDto existingProfile = candidateProfileService.getMyProfile(principal);
            StagedProfileData stagedData = deserializeStagedData(staging);

            EnrichmentEvaluationResult eval = policyEngine.evaluate(existingProfile, stagedData);

            // Apply non-conflicting personal info changes
            CandidateProfileUpdateRequest personalInfoUpdate = new CandidateProfileUpdateRequest();
            boolean hasPersonalInfoUpdates = false;

            for (ProposedFieldChange change : eval.getFieldChanges()) {
                if (change.isShouldApply() && "Personal Info".equals(change.getSectionName())) {
                    hasPersonalInfoUpdates = true;
                    applyPersonalInfoField(personalInfoUpdate, change.getFieldIdentifier(), change.getAppliedValue());
                }
            }

            if (hasPersonalInfoUpdates) {
                try {
                    candidateProfileService.updateMyProfile(principal, personalInfoUpdate);
                    recordAudit(operation, candidate, candidate, EnrichmentAuditAction.FIELD_UPDATED, "personal_info",
                            "Auto-filled missing personal info fields from approved resume");
                } catch (Exception e) {
                    log.error("Failed to update candidate personal info during enrichment", e);
                }
            }

            // Apply non-conflicting records
            for (ProposedFieldChange change : eval.getFieldChanges()) {
                if (change.isShouldApply() && change.getEntityPayload() != null) {
                    try {
                        if (change.getEntityPayload() instanceof CandidateSkillDto skillDto) {
                            candidateProfileService.addSkill(principal, skillDto);
                            recordAudit(operation, candidate, candidate, EnrichmentAuditAction.RECORD_ADDED, change.getFieldIdentifier(),
                                    "Added skill: " + skillDto.getSkillName());
                        } else if (change.getEntityPayload() instanceof CandidateEmploymentDto empDto) {
                            candidateProfileService.addEmployment(principal, empDto);
                            recordAudit(operation, candidate, candidate, EnrichmentAuditAction.RECORD_ADDED, change.getFieldIdentifier(),
                                    "Added employment: " + empDto.getCompanyName() + " - " + empDto.getJobTitle());
                        } else if (change.getEntityPayload() instanceof CandidateEducationDto eduDto) {
                            candidateProfileService.addEducation(principal, eduDto);
                            recordAudit(operation, candidate, candidate, EnrichmentAuditAction.RECORD_ADDED, change.getFieldIdentifier(),
                                    "Added education: " + eduDto.getInstitution() + " - " + eduDto.getDegree());
                        } else if (change.getEntityPayload() instanceof CandidateCertificationDto certDto) {
                            candidateProfileService.addCertification(principal, certDto);
                            recordAudit(operation, candidate, candidate, EnrichmentAuditAction.RECORD_ADDED, change.getFieldIdentifier(),
                                    "Added certification: " + certDto.getName());
                        } else if (change.getEntityPayload() instanceof CandidateProjectDto projDto) {
                            candidateProfileService.addProject(principal, projDto);
                            recordAudit(operation, candidate, candidate, EnrichmentAuditAction.RECORD_ADDED, change.getFieldIdentifier(),
                                    "Added project: " + projDto.getTitle());
                        }
                    } catch (Exception e) {
                        log.error("Failed to add profile record for {}: {}", change.getFieldIdentifier(), e.getMessage());
                    }
                }
            }

            // Persist field changes
            for (ProposedFieldChange change : eval.getFieldChanges()) {
                ProfileEnrichmentFieldChangeEntity fce = ProfileEnrichmentFieldChangeEntity.builder()
                        .enrichment(operation)
                        .candidate(candidate)
                        .sectionName(change.getSectionName())
                        .fieldIdentifier(change.getFieldIdentifier())
                        .previousValue(change.getPreviousValue())
                        .proposedValue(change.getProposedValue())
                        .appliedValue(change.getAppliedValue())
                        .changeType(change.getChangeType())
                        .resolutionMethod(change.getResolutionMethod())
                        .build();
                fieldChangeRepository.save(fce);
            }

            // Persist conflicts
            for (ProposedConflict pc : eval.getConflicts()) {
                ProfileEnrichmentConflictEntity ce = ProfileEnrichmentConflictEntity.builder()
                        .enrichment(operation)
                        .candidate(candidate)
                        .sectionName(pc.getSectionName())
                        .fieldIdentifier(pc.getFieldIdentifier())
                        .existingValue(pc.getExistingValue())
                        .proposedValue(pc.getProposedValue())
                        .conflictCategory(pc.getConflictCategory())
                        .status(EnrichmentConflictStatus.UNRESOLVED)
                        .resolutionNotes(pc.getNotes())
                        .build();
                conflictRepository.save(ce);

                recordAudit(operation, candidate, candidate, EnrichmentAuditAction.CONFLICT_RECORDED, pc.getFieldIdentifier(),
                        "Conflict detected in section '" + pc.getSectionName() + "' for field '" + pc.getFieldIdentifier() + "'");
            }

            // Update operation counts and status
            operation.setFieldsExaminedCount(eval.getFieldsExaminedCount());
            operation.setFieldsAddedCount(eval.getFieldsAddedCount());
            operation.setFieldsUpdatedCount(eval.getFieldsUpdatedCount());
            operation.setConflictsCount(eval.getConflictsCount());
            operation.setDuplicatesSkippedCount(eval.getDuplicatesSkippedCount());
            operation.setStatus(eval.getConflictsCount() > 0
                    ? EnrichmentOperationStatus.COMPLETED_WITH_CONFLICTS
                    : EnrichmentOperationStatus.COMPLETED);
            operation.setCompletedAt(LocalDateTime.now());
            operation = operationRepository.save(operation);

            recordAudit(operation, candidate, candidate, EnrichmentAuditAction.ENRICHMENT_COMPLETED, null,
                    "Enrichment completed with status: " + operation.getStatus() +
                            " (Examined: " + operation.getFieldsExaminedCount() +
                            ", Added: " + operation.getFieldsAddedCount() +
                            ", Conflicts: " + operation.getConflictsCount() + ")");

            return mapOperationToDto(operation);

        } catch (Exception e) {
            log.error("Profile enrichment operation failed for staging ID: {}", staging.getId(), e);
            operation.setStatus(EnrichmentOperationStatus.FAILED);
            operation.setErrorMessage(e.getMessage());
            operation.setCompletedAt(LocalDateTime.now());
            operationRepository.save(operation);

            recordAudit(operation, candidate, candidate, EnrichmentAuditAction.ENRICHMENT_FAILED, null,
                    "Enrichment failed: " + e.getMessage());

            throw new BadRequestException("Enrichment operation failed: " + e.getMessage());
        }
    }

    private void applyPersonalInfoField(CandidateProfileUpdateRequest req, String field, String value) {
        switch (field) {
            case "headline" -> req.setHeadline(value);
            case "summary" -> req.setSummary(value);
            case "phone" -> req.setPhone(value);
            case "city" -> req.setCity(value);
            case "country" -> req.setCountry(value);
            case "websiteUrl" -> req.setWebsiteUrl(value);
            case "linkedinUrl" -> req.setLinkedinUrl(value);
            case "githubUrl" -> req.setGithubUrl(value);
            case "portfolioUrl" -> req.setPortfolioUrl(value);
            default -> {}
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileEnrichmentOperationDto getLatestEnrichment(UserPrincipal principal) {
        if (principal == null) throw new BadRequestException("User principal is required");
        return operationRepository.findTopByCandidateIdOrderByCreatedAtDesc(principal.getId())
                .map(this::mapOperationToDto)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileEnrichmentOperationDto getEnrichmentById(UserPrincipal principal, Long enrichmentId) {
        if (principal == null) throw new BadRequestException("User principal is required");
        ProfileEnrichmentOperationEntity entity = operationRepository.findById(enrichmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrichment operation not found with id: " + enrichmentId));

        if (!entity.getCandidate().getId().equals(principal.getId())) {
            throw new BadRequestException("Access denied: You do not own this enrichment record");
        }
        return mapOperationToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProfileEnrichmentOperationDto> listEnrichmentHistory(UserPrincipal principal) {
        if (principal == null) throw new BadRequestException("User principal is required");
        return operationRepository.findByCandidateIdOrderByCreatedAtDesc(principal.getId()).stream()
                .map(this::mapOperationToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProfileEnrichmentFieldChangeDto> getFieldChanges(UserPrincipal principal, Long enrichmentId) {
        if (principal == null) throw new BadRequestException("User principal is required");
        ProfileEnrichmentOperationEntity operation = operationRepository.findById(enrichmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Enrichment operation not found with id: " + enrichmentId));

        if (!operation.getCandidate().getId().equals(principal.getId())) {
            throw new BadRequestException("Access denied to field changes");
        }

        return fieldChangeRepository.findByEnrichmentIdOrderByCreatedAtAsc(enrichmentId).stream()
                .map(this::mapFieldChangeToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProfileEnrichmentConflictDto> getUnresolvedConflicts(UserPrincipal principal) {
        if (principal == null) throw new BadRequestException("User principal is required");
        return conflictRepository.findByCandidateIdAndStatusOrderByCreatedAtDesc(principal.getId(), EnrichmentConflictStatus.UNRESOLVED)
                .stream()
                .map(this::mapConflictToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileEnrichmentConflictDto getConflictById(UserPrincipal principal, Long conflictId) {
        if (principal == null) throw new BadRequestException("User principal is required");
        ProfileEnrichmentConflictEntity conflict = conflictRepository.findById(conflictId)
                .orElseThrow(() -> new ResourceNotFoundException("Conflict record not found with id: " + conflictId));

        if (!conflict.getCandidate().getId().equals(principal.getId())) {
            throw new BadRequestException("Access denied to conflict record");
        }
        return mapConflictToDto(conflict);
    }

    @Override
    @Transactional
    public ProfileEnrichmentConflictDto resolveConflict(UserPrincipal principal, Long conflictId, ResolveConflictRequest request) {
        if (principal == null) throw new BadRequestException("User principal is required");
        if (request == null || request.getAction() == null) {
            throw new BadRequestException("Resolution action is required");
        }

        User candidate = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + principal.getId()));

        ProfileEnrichmentConflictEntity conflict = conflictRepository.findById(conflictId)
                .orElseThrow(() -> new ResourceNotFoundException("Conflict record not found with id: " + conflictId));

        if (!conflict.getCandidate().getId().equals(candidate.getId())) {
            throw new BadRequestException("Access denied to conflict record");
        }

        conflict.setResolvedBy(candidate);
        conflict.setResolvedAt(LocalDateTime.now());
        conflict.setResolutionNotes(request.getResolutionNotes());
        conflict.setResolutionStrategy(request.getAction().name());

        switch (request.getAction()) {
            case KEEP_EXISTING -> {
                conflict.setStatus(EnrichmentConflictStatus.RESOLVED_KEEP_EXISTING);
                recordAudit(conflict.getEnrichment(), candidate, candidate, EnrichmentAuditAction.CONFLICT_RESOLVED,
                        conflict.getFieldIdentifier(), "Resolved conflict by keeping existing profile value: " + conflict.getExistingValue());
            }
            case ACCEPT_PROPOSED -> {
                conflict.setStatus(EnrichmentConflictStatus.RESOLVED_ACCEPT_PROPOSED);
                applyResolvedValue(principal, conflict.getSectionName(), conflict.getFieldIdentifier(), conflict.getProposedValue());
                recordAudit(conflict.getEnrichment(), candidate, candidate, EnrichmentAuditAction.CONFLICT_RESOLVED,
                        conflict.getFieldIdentifier(), "Resolved conflict by accepting proposed value: " + conflict.getProposedValue());
                recordAudit(conflict.getEnrichment(), candidate, candidate, EnrichmentAuditAction.FIELD_UPDATED,
                        conflict.getFieldIdentifier(), "Updated field to proposed value: " + conflict.getProposedValue());
            }
            case EDIT_AND_APPLY -> {
                if (request.getCustomValue() == null || request.getCustomValue().trim().isEmpty()) {
                    throw new BadRequestException("Custom value is required when resolution action is EDIT_AND_APPLY");
                }
                conflict.setStatus(EnrichmentConflictStatus.RESOLVED_EDIT_AND_APPLY);
                applyResolvedValue(principal, conflict.getSectionName(), conflict.getFieldIdentifier(), request.getCustomValue().trim());
                recordAudit(conflict.getEnrichment(), candidate, candidate, EnrichmentAuditAction.CONFLICT_RESOLVED,
                        conflict.getFieldIdentifier(), "Resolved conflict with edited custom value: " + request.getCustomValue());
                recordAudit(conflict.getEnrichment(), candidate, candidate, EnrichmentAuditAction.FIELD_UPDATED,
                        conflict.getFieldIdentifier(), "Updated field to custom value: " + request.getCustomValue());
            }
            case DEFER -> {
                conflict.setStatus(EnrichmentConflictStatus.DEFERRED);
                recordAudit(conflict.getEnrichment(), candidate, candidate, EnrichmentAuditAction.CONFLICT_RECORDED,
                        conflict.getFieldIdentifier(), "Deferred conflict resolution: " + request.getResolutionNotes());
            }
        }

        conflict = conflictRepository.save(conflict);

        // Check if all conflicts for this enrichment are now resolved
        ProfileEnrichmentOperationEntity op = conflict.getEnrichment();
        if (op != null) {
            long remaining = conflictRepository.findByEnrichmentIdOrderByCreatedAtAsc(op.getId()).stream()
                    .filter(c -> c.getStatus() == EnrichmentConflictStatus.UNRESOLVED)
                    .count();
            if (remaining == 0 && op.getStatus() == EnrichmentOperationStatus.COMPLETED_WITH_CONFLICTS) {
                op.setStatus(EnrichmentOperationStatus.COMPLETED);
                operationRepository.save(op);
            }
        }

        return mapConflictToDto(conflict);
    }

    private void applyResolvedValue(UserPrincipal principal, String section, String field, String value) {
        if ("Personal Info".equalsIgnoreCase(section)) {
            CandidateProfileUpdateRequest req = new CandidateProfileUpdateRequest();
            applyPersonalInfoField(req, field, value);
            candidateProfileService.updateMyProfile(principal, req);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileEnrichmentSummaryDto getEnrichmentSummary(UserPrincipal principal) {
        if (principal == null) throw new BadRequestException("User principal is required");
        Long candidateId = principal.getId();

        List<ProfileEnrichmentOperationEntity> operations = operationRepository.findByCandidateIdOrderByCreatedAtDesc(candidateId);
        long totalOps = operations.size();
        long examined = operations.stream().mapToLong(ProfileEnrichmentOperationEntity::getFieldsExaminedCount).sum();
        long added = operations.stream().mapToLong(ProfileEnrichmentOperationEntity::getFieldsAddedCount).sum();
        long updated = operations.stream().mapToLong(ProfileEnrichmentOperationEntity::getFieldsUpdatedCount).sum();
        long skipped = operations.stream().mapToLong(ProfileEnrichmentOperationEntity::getDuplicatesSkippedCount).sum();

        long unresolvedConflicts = conflictRepository.countByCandidateIdAndStatus(candidateId, EnrichmentConflictStatus.UNRESOLVED);
        long resolvedKeep = conflictRepository.countByCandidateIdAndStatus(candidateId, EnrichmentConflictStatus.RESOLVED_KEEP_EXISTING);
        long resolvedAccept = conflictRepository.countByCandidateIdAndStatus(candidateId, EnrichmentConflictStatus.RESOLVED_ACCEPT_PROPOSED);
        long resolvedEdit = conflictRepository.countByCandidateIdAndStatus(candidateId, EnrichmentConflictStatus.RESOLVED_EDIT_AND_APPLY);

        LocalDateTime lastDate = operations.isEmpty() ? null : operations.get(0).getCreatedAt();
        String lastStatus = operations.isEmpty() ? "NONE" : operations.get(0).getStatus().name();

        return ProfileEnrichmentSummaryDto.builder()
                .candidateId(candidateId)
                .totalEnrichmentsCount(totalOps)
                .totalFieldsExamined(examined)
                .totalFieldsAdded(added)
                .totalFieldsUpdated(updated)
                .totalDuplicatesSkipped(skipped)
                .unresolvedConflictsCount(unresolvedConflicts)
                .resolvedConflictsCount(resolvedKeep + resolvedAccept + resolvedEdit)
                .lastEnrichmentDate(lastDate)
                .lastEnrichmentStatus(lastStatus)
                .build();
    }

    private void recordAudit(ProfileEnrichmentOperationEntity op, User candidate, User actor,
                             EnrichmentAuditAction action, String fieldIdentifier, String details) {
        try {
            ProfileEnrichmentAuditEventEntity audit = ProfileEnrichmentAuditEventEntity.builder()
                    .enrichment(op)
                    .candidate(candidate)
                    .actor(actor)
                    .actionType(action)
                    .fieldIdentifier(fieldIdentifier)
                    .details(details)
                    .build();
            auditEventRepository.save(audit);
        } catch (Exception e) {
            log.error("Failed to record enrichment audit event: {}", e.getMessage());
        }
    }

    private ProfileEnrichmentOperationDto mapOperationToDto(ProfileEnrichmentOperationEntity e) {
        if (e == null) return null;
        return ProfileEnrichmentOperationDto.builder()
                .id(e.getId())
                .enrichmentKey(e.getEnrichmentKey())
                .idempotencyKey(e.getIdempotencyKey())
                .candidateId(e.getCandidate() != null ? e.getCandidate().getId() : null)
                .stagingId(e.getStaging() != null ? e.getStaging().getId() : null)
                .resumeVersionId(e.getResumeVersion() != null ? e.getResumeVersion().getId() : null)
                .documentId(e.getDocument() != null ? e.getDocument().getId() : null)
                .status(e.getStatus())
                .fieldsExaminedCount(e.getFieldsExaminedCount())
                .fieldsAddedCount(e.getFieldsAddedCount())
                .fieldsUpdatedCount(e.getFieldsUpdatedCount())
                .conflictsCount(e.getConflictsCount())
                .duplicatesSkippedCount(e.getDuplicatesSkippedCount())
                .failuresCount(e.getFailuresCount())
                .errorMessage(e.getErrorMessage())
                .startedAt(e.getStartedAt())
                .completedAt(e.getCompletedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private ProfileEnrichmentFieldChangeDto mapFieldChangeToDto(ProfileEnrichmentFieldChangeEntity e) {
        if (e == null) return null;
        return ProfileEnrichmentFieldChangeDto.builder()
                .id(e.getId())
                .enrichmentId(e.getEnrichment() != null ? e.getEnrichment().getId() : null)
                .candidateId(e.getCandidate() != null ? e.getCandidate().getId() : null)
                .sectionName(e.getSectionName())
                .fieldIdentifier(e.getFieldIdentifier())
                .previousValue(e.getPreviousValue())
                .proposedValue(e.getProposedValue())
                .appliedValue(e.getAppliedValue())
                .changeType(e.getChangeType())
                .resolutionMethod(e.getResolutionMethod())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private StagedProfileData deserializeStagedData(ResumeExtractionStagingEntity staging) {
        String json = staging.getApprovedDataJson();
        if (json == null || json.trim().isEmpty()) {
            json = staging.getCandidateEditedJson();
        }
        if (json == null || json.trim().isEmpty()) {
            json = staging.getRawExtractedJson();
        }
        if (json == null || json.trim().isEmpty()) {
            return new StagedProfileData();
        }
        try {
            return objectMapper.readValue(json, StagedProfileData.class);
        } catch (Exception e) {
            log.error("Failed to deserialize staged resume profile JSON: {}", e.getMessage());
            return new StagedProfileData();
        }
    }

    private ProfileEnrichmentConflictDto mapConflictToDto(ProfileEnrichmentConflictEntity e) {
        if (e == null) return null;
        return ProfileEnrichmentConflictDto.builder()
                .id(e.getId())
                .enrichmentId(e.getEnrichment() != null ? e.getEnrichment().getId() : null)
                .candidateId(e.getCandidate() != null ? e.getCandidate().getId() : null)
                .sectionName(e.getSectionName())
                .fieldIdentifier(e.getFieldIdentifier())
                .existingValue(e.getExistingValue())
                .proposedValue(e.getProposedValue())
                .conflictCategory(e.getConflictCategory())
                .status(e.getStatus())
                .resolutionStrategy(e.getResolutionStrategy())
                .resolutionNotes(e.getResolutionNotes())
                .resolvedById(e.getResolvedBy() != null ? e.getResolvedBy().getId() : null)
                .resolvedAt(e.getResolvedAt())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}
