package com.hyrrapp.modules.resumeintelligence.duplicate.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.CandidateReconciliationRequest;
import com.hyrrapp.modules.resumeintelligence.duplicate.dto.CandidateReconciliationResultDto;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.CandidateReconciliationAuditEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.entity.DuplicateDetectionCaseEntity;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationAction;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.ReconciliationStatus;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.CandidateReconciliationAuditRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.repository.DuplicateDetectionCaseRepository;
import com.hyrrapp.modules.resumeintelligence.duplicate.service.CandidateRecordReconciliationService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserEducation;
import com.hyrrapp.modules.user.entity.UserExperience;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.repository.UserEducationRepository;
import com.hyrrapp.modules.user.repository.UserExperienceRepository;
import com.hyrrapp.modules.user.repository.UserSkillRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CandidateRecordReconciliationServiceImpl implements CandidateRecordReconciliationService {

    private final DuplicateDetectionCaseRepository duplicateCaseRepository;
    private final CandidateReconciliationAuditRepository auditRepository;
    private final UserRepository userRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserEducationRepository userEducationRepository;

    private final ObjectProvider<JobApplicationRepository> applicationRepoProvider;

    public CandidateRecordReconciliationServiceImpl(
            DuplicateDetectionCaseRepository duplicateCaseRepository,
            CandidateReconciliationAuditRepository auditRepository,
            UserRepository userRepository,
            UserDocumentRepository userDocumentRepository,
            UserSkillRepository userSkillRepository,
            UserExperienceRepository userExperienceRepository,
            UserEducationRepository userEducationRepository,
            ObjectProvider<JobApplicationRepository> applicationRepoProvider
    ) {
        this.duplicateCaseRepository = duplicateCaseRepository;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
        this.userDocumentRepository = userDocumentRepository;
        this.userSkillRepository = userSkillRepository;
        this.userExperienceRepository = userExperienceRepository;
        this.userEducationRepository = userEducationRepository;
        this.applicationRepoProvider = applicationRepoProvider;
    }

    @Override
    @Transactional
    public CandidateReconciliationResultDto reconcileCandidates(
            UserPrincipal principal,
            Long caseId,
            CandidateReconciliationRequest request
    ) {
        assertAdminOrRecruiter(principal);

        if (request == null) {
            throw new BadRequestException("Reconciliation request cannot be null");
        }
        if (!Boolean.TRUE.equals(request.getConfirmAcknowledge())) {
            throw new BadRequestException("Explicit confirmation acknowledgment is required to reconcile candidate records.");
        }

        Long canonicalId = request.getCanonicalCandidateId();
        Long mergedId = request.getMergedCandidateId();

        if (canonicalId == null || mergedId == null) {
            throw new BadRequestException("Both canonical and merged candidate IDs must be specified.");
        }
        if (canonicalId.equals(mergedId)) {
            throw new BadRequestException("Cannot reconcile candidate into themselves (prohibited self-referential reconciliation).");
        }

        User canonicalCandidate = userRepository.findById(canonicalId)
                .orElseThrow(() -> new ResourceNotFoundException("Canonical candidate not found: " + canonicalId));
        User mergedCandidate = userRepository.findById(mergedId)
                .orElseThrow(() -> new ResourceNotFoundException("Merged candidate not found: " + mergedId));

        if (mergedCandidate.isDeleted() || (mergedCandidate.getStatus() != null && mergedCandidate.getStatus().startsWith("MERGED_INTO_"))) {
            throw new BadRequestException("Candidate #" + mergedId + " is already reconciled or deactivated.");
        }

        User actorUser = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Actor user not found: " + principal.getId()));

        DuplicateDetectionCaseEntity caseEntity = null;
        if (caseId != null) {
            caseEntity = duplicateCaseRepository.findById(caseId).orElse(null);
        }

        List<String> actionsSummary = new ArrayList<>();
        int docCount = 0;
        int appCount = 0;
        int interviewCount = 0;
        int skillCount = 0;
        int expCount = 0;
        int eduCount = 0;

        // 1. Reassign Documents
        if (request.isReconcileDocuments()) {
            List<UserDocument> mergedDocs = userDocumentRepository.findByUserIdOrderByCreatedAtDesc(mergedId);
            for (UserDocument doc : mergedDocs) {
                doc.setUser(canonicalCandidate);
                userDocumentRepository.save(doc);
                docCount++;
            }
            if (docCount > 0) {
                actionsSummary.add("Reassigned " + docCount + " resume document(s) to canonical candidate #" + canonicalId);
                recordAudit(caseEntity, canonicalCandidate, mergedCandidate, actorUser,
                        ReconciliationAction.RECONCILE_DOCUMENTS,
                        "Reassigned " + docCount + " document(s)", docCount);
            }
        }

        // 2. Reassign Job Applications
        if (request.isReconcileApplications()) {
            JobApplicationRepository appRepo = applicationRepoProvider.getIfAvailable();
            if (appRepo != null) {
                List<JobApplication> apps = appRepo.findByUserIdOrderByCreatedAtDesc(mergedId);
                for (JobApplication app : apps) {
                    app.setUser(canonicalCandidate);
                    appRepo.save(app);
                    appCount++;
                }
                if (appCount > 0) {
                    actionsSummary.add("Reassigned " + appCount + " job application(s) to canonical candidate #" + canonicalId);
                    recordAudit(caseEntity, canonicalCandidate, mergedCandidate, actorUser,
                            ReconciliationAction.RECONCILE_APPLICATIONS,
                            "Reassigned " + appCount + " job application(s)", appCount);
                }
            }
        }

        // 3. Reassign & Deduplicate Profile Data (Skills, Experiences, Education)
        if (request.isReconcileProfileData()) {
            // Skills
            List<UserSkill> canonicalSkills = userSkillRepository.findByUserIdWithSkill(canonicalId);
            Set<Long> existingSkillIds = canonicalSkills.stream()
                    .filter(s -> s.getSkill() != null)
                    .map(s -> s.getSkill().getId())
                    .collect(Collectors.toSet());

            List<UserSkill> mergedSkills = userSkillRepository.findByUserIdWithSkill(mergedId);
            for (UserSkill ms : mergedSkills) {
                if (ms.getSkill() != null && !existingSkillIds.contains(ms.getSkill().getId())) {
                    UserSkill cloned = UserSkill.builder()
                            .userId(canonicalId)
                            .skill(ms.getSkill())
                            .proficiencyLevel(ms.getProficiencyLevel())
                            .yearsOfExperience(ms.getYearsOfExperience())
                            .build();
                    userSkillRepository.save(cloned);
                    existingSkillIds.add(ms.getSkill().getId());
                    skillCount++;
                }
            }

            // Experiences
            List<UserExperience> mergedExps = userExperienceRepository.findByUserIdOrderByStartYearDesc(mergedId);
            for (UserExperience ue : mergedExps) {
                UserExperience clonedExp = UserExperience.builder()
                        .userId(canonicalId)
                        .companyName(ue.getCompanyName())
                        .title(ue.getTitle())
                        .startYear(ue.getStartYear())
                        .endYear(ue.getEndYear())
                        .currentlyWorking(ue.getCurrentlyWorking())
                        .description(ue.getDescription())
                        .location(ue.getLocation())
                        .build();
                userExperienceRepository.save(clonedExp);
                expCount++;
            }

            // Educations
            List<UserEducation> mergedEdus = userEducationRepository.findByUserIdOrderByStartYearDesc(mergedId);
            for (UserEducation ued : mergedEdus) {
                UserEducation clonedEdu = UserEducation.builder()
                        .userId(canonicalId)
                        .degree(ued.getDegree())
                        .fieldOfStudy(ued.getFieldOfStudy())
                        .school(ued.getSchool())
                        .startYear(ued.getStartYear())
                        .endYear(ued.getEndYear())
                        .grade(ued.getGrade())
                        .activities(ued.getActivities())
                        .build();
                userEducationRepository.save(clonedEdu);
                eduCount++;
            }

            int profileItems = skillCount + expCount + eduCount;
            if (profileItems > 0) {
                actionsSummary.add(String.format("Migrated profile items (%d skills, %d experiences, %d educations) into canonical profile",
                        skillCount, expCount, eduCount));
                recordAudit(caseEntity, canonicalCandidate, mergedCandidate, actorUser,
                        ReconciliationAction.RECONCILE_PROFILE_DATA,
                        String.format("Migrated %d skills, %d experiences, %d educations", skillCount, expCount, eduCount),
                        profileItems);
            }
        }

        // 4. Mark Merged Account as Deactivated / Merged (Safe Soft-Retirement)
        mergedCandidate.setActive(false);
        mergedCandidate.setStatus("MERGED_INTO_" + canonicalId);
        mergedCandidate.setDeleted(true);
        mergedCandidate.setDeletedAt(LocalDateTime.now());
        userRepository.save(mergedCandidate);

        actionsSummary.add("Safely retired duplicate candidate account #" + mergedId + " (merged into #" + canonicalId + ")");
        recordAudit(caseEntity, canonicalCandidate, mergedCandidate, actorUser,
                ReconciliationAction.DEACTIVATE_MERGED_ACCOUNT,
                "Retired duplicate account #" + mergedId + " (status: MERGED_INTO_" + canonicalId + ")", 1);

        // 5. Update Duplicate Case if present
        if (caseEntity != null) {
            caseEntity.setReconciliationStatus(ReconciliationStatus.RECONCILED_SUCCESS);
            caseEntity.setReviewStatus(DuplicateReviewStatus.RECONCILED);
            caseEntity.setReconciledByUser(actorUser);
            caseEntity.setReconciledAt(LocalDateTime.now());
            caseEntity.setReconciliationNotes(request.getNotes() != null ? request.getNotes() : "Reconciliation completed successfully.");
            duplicateCaseRepository.save(caseEntity);
        }

        recordAudit(caseEntity, canonicalCandidate, mergedCandidate, actorUser,
                ReconciliationAction.RECONCILIATION_COMPLETED,
                "Reconciliation completed successfully between canonical #" + canonicalId + " and merged #" + mergedId,
                docCount + appCount + skillCount + expCount + eduCount);

        log.info("Candidate reconciliation completed: Source #{} merged into Canonical #{} by user #{}",
                mergedId, canonicalId, principal.getId());

        return CandidateReconciliationResultDto.builder()
                .success(true)
                .status(ReconciliationStatus.RECONCILED_SUCCESS)
                .canonicalCandidateId(canonicalId)
                .canonicalCandidateName(canonicalCandidate.getName())
                .mergedCandidateId(mergedId)
                .mergedCandidateName(mergedCandidate.getName())
                .reconciledDocumentsCount(docCount)
                .reconciledApplicationsCount(appCount)
                .reconciledInterviewsCount(interviewCount)
                .reconciledSkillsCount(skillCount)
                .reconciledExperiencesCount(expCount)
                .reconciledEducationsCount(eduCount)
                .actionsSummary(actionsSummary)
                .message("Candidate records reconciled safely. Merged account #" + mergedId + " has been retired into canonical account #" + canonicalId + ".")
                .reconciledAt(LocalDateTime.now())
                .build();
    }

    private void recordAudit(
            DuplicateDetectionCaseEntity detectionCase,
            User canonical,
            User merged,
            User actor,
            ReconciliationAction action,
            String details,
            int count
    ) {
        CandidateReconciliationAuditEntity audit = CandidateReconciliationAuditEntity.builder()
                .detectionCase(detectionCase)
                .canonicalCandidate(canonical)
                .mergedCandidate(merged)
                .actorUser(actor)
                .action(action)
                .details(details)
                .reconciledEntitiesCount(count)
                .createdAt(LocalDateTime.now())
                .build();
        auditRepository.save(audit);
    }

    private void assertAdminOrRecruiter(UserPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }
        boolean isAuthorized = principal.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_ADMIN") ||
                a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                a.getAuthority().equals("ROLE_RECRUITER")
        );
        if (!isAuthorized) {
            throw new AccessDeniedException("Access denied: only administrators and authorized recruitment officers may reconcile candidate records.");
        }
    }
}

