package com.hyrrapp.modules.recruitment.talentpool.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.matrix.FeatureAccessEvaluationDto;
import com.hyrrapp.modules.billing.matrix.FeatureEntitlementMatrixService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recruitment.talentpool.dto.*;
import com.hyrrapp.modules.recruitment.talentpool.entity.*;
import com.hyrrapp.modules.recruitment.talentpool.repository.*;
import com.hyrrapp.modules.user.entity.ProfileVisibilityMode;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.entity.UserProfilePrivacy;
import com.hyrrapp.modules.user.entity.UserSkill;
import com.hyrrapp.modules.user.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruiterTalentPoolServiceImpl implements RecruiterTalentPoolService {

    private final TalentPoolRepository talentPoolRepository;
    private final TalentPoolMemberRepository talentPoolMemberRepository;
    private final TalentPoolMemberTagRepository talentPoolMemberTagRepository;
    private final RecruiterCandidateNoteRepository recruiterCandidateNoteRepository;
    private final SavedCandidateCohortRepository savedCandidateCohortRepository;
    private final TalentPoolActivityLogRepository talentPoolActivityLogRepository;

    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final UserProfilePrivacyRepository userProfilePrivacyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserSkillRepository userSkillRepository;
    private final UserExperienceRepository userExperienceRepository;
    private final UserDocumentRepository userDocumentRepository;

    private final FeatureEntitlementMatrixService featureEntitlementMatrixService;
    private final ObjectMapper objectMapper;

    // =========================================================================
    // 1. TALENT POOL LIFECYCLE
    // =========================================================================

    @Override
    @Transactional
    public TalentPoolResponse createPool(Long companyId, TalentPoolCreateRequest request, User caller) {
        validateRecruiterAccess(companyId, caller);

        if (request == null || request.getName() == null || request.getName().trim().isBlank()) {
            throw new BadRequestException("Talent pool name is required");
        }
        String cleanName = request.getName().trim();

        // Enforce quota limits via Feature Matrix
        long currentCount = talentPoolRepository.countByCompanyIdAndStatus(companyId, TalentPoolStatus.ACTIVE);
        FeatureAccessEvaluationDto eval = featureEntitlementMatrixService.evaluateAccess(
                caller, "TALENT_POOLS", companyId, null, currentCount
        );
        if (!eval.isOverallAllowed()) {
            throw new BadRequestException(eval.getDenialReason() != null ? eval.getDenialReason() : "Talent pool creation limit reached for your subscription tier");
        }

        // Check duplicate name within company
        Optional<TalentPool> duplicate = talentPoolRepository.findByCompanyIdAndNameIgnoreCaseAndStatus(
                companyId, cleanName, TalentPoolStatus.ACTIVE
        );
        if (duplicate.isPresent()) {
            throw new BadRequestException("An active talent pool with this name already exists");
        }

        TalentPool pool = TalentPool.builder()
                .companyId(companyId)
                .name(cleanName)
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .category(request.getCategory() != null && !request.getCategory().isBlank() ? request.getCategory().trim().toUpperCase() : "GENERAL")
                .sharingScope(request.getSharingScope() != null ? request.getSharingScope() : TalentPoolSharingScope.TEAM)
                .status(TalentPoolStatus.ACTIVE)
                .createdByUserId(caller.getId())
                .build();

        TalentPool saved = talentPoolRepository.save(pool);
        logActivity(companyId, saved.getId(), caller.getId(), PoolActivityType.POOL_CREATED, "Created talent pool: " + saved.getName());

        return mapToPoolResponse(saved, 0L, caller.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TalentPoolResponse> getPools(Long companyId, User caller) {
        validateRecruiterAccess(companyId, caller);

        List<TalentPool> pools = talentPoolRepository.findByCompanyIdAndStatusOrderByUpdatedAtDesc(companyId, TalentPoolStatus.ACTIVE);
        return pools.stream().map(p -> {
            long memberCount = talentPoolMemberRepository.countByPoolIdAndStatus(p.getId(), MemberStatus.ACTIVE);
            String creatorName = resolveUserName(p.getCreatedByUserId());
            return mapToPoolResponse(p, memberCount, creatorName);
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TalentPoolDetailResponse getPoolDetail(Long companyId, Long poolId, User caller) {
        validateRecruiterAccess(companyId, caller);

        TalentPool pool = talentPoolRepository.findByIdAndCompanyId(poolId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found"));

        List<TalentPoolMemberResponse> members = getPoolMembers(companyId, poolId, caller);
        List<TalentPoolActivityLogResponse> activity = talentPoolActivityLogRepository.findByPoolIdOrderByCreatedAtDesc(poolId)
                .stream()
                .limit(20)
                .map(this::mapToActivityResponse)
                .collect(Collectors.toList());

        long activeCount = members.size();
        String creatorName = resolveUserName(pool.getCreatedByUserId());
        TalentPoolResponse poolSummary = mapToPoolResponse(pool, activeCount, creatorName);

        return TalentPoolDetailResponse.builder()
                .pool(poolSummary)
                .members(members)
                .recentActivity(activity)
                .build();
    }

    @Override
    @Transactional
    public TalentPoolResponse updatePool(Long companyId, Long poolId, TalentPoolUpdateRequest request, User caller) {
        validateRecruiterAccess(companyId, caller);

        TalentPool pool = talentPoolRepository.findByIdAndCompanyId(poolId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found"));

        if (request.getName() != null && !request.getName().trim().isBlank()) {
            String newName = request.getName().trim();
            if (!newName.equalsIgnoreCase(pool.getName())) {
                Optional<TalentPool> dup = talentPoolRepository.findByCompanyIdAndNameIgnoreCaseAndStatus(
                        companyId, newName, TalentPoolStatus.ACTIVE
                );
                if (dup.isPresent() && !dup.get().getId().equals(pool.getId())) {
                    throw new BadRequestException("An active talent pool with this name already exists");
                }
                pool.setName(newName);
            }
        }

        if (request.getDescription() != null) {
            pool.setDescription(request.getDescription().trim());
        }
        if (request.getCategory() != null && !request.getCategory().isBlank()) {
            pool.setCategory(request.getCategory().trim().toUpperCase());
        }
        if (request.getSharingScope() != null) {
            pool.setSharingScope(request.getSharingScope());
        }
        if (request.getStatus() != null) {
            pool.setStatus(request.getStatus());
        }

        TalentPool updated = talentPoolRepository.save(pool);
        logActivity(companyId, updated.getId(), caller.getId(), PoolActivityType.POOL_UPDATED, "Updated talent pool details: " + updated.getName());

        long count = talentPoolMemberRepository.countByPoolIdAndStatus(poolId, MemberStatus.ACTIVE);
        return mapToPoolResponse(updated, count, resolveUserName(updated.getCreatedByUserId()));
    }

    @Override
    @Transactional
    public void archivePool(Long companyId, Long poolId, User caller) {
        validateRecruiterAccess(companyId, caller);

        TalentPool pool = talentPoolRepository.findByIdAndCompanyId(poolId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found"));

        pool.setStatus(TalentPoolStatus.ARCHIVED);
        talentPoolRepository.save(pool);

        logActivity(companyId, pool.getId(), caller.getId(), PoolActivityType.POOL_ARCHIVED, "Archived talent pool: " + pool.getName());
    }

    // =========================================================================
    // 2. POOL MEMBERSHIP & CANDIDATE PRIVACY CHECKS
    // =========================================================================

    @Override
    @Transactional
    public TalentPoolMemberResponse addMemberToPool(Long companyId, Long poolId, AddPoolMemberRequest request, User caller) {
        validateRecruiterAccess(companyId, caller);

        if (request == null || request.getCandidateUserId() == null) {
            throw new BadRequestException("Candidate user ID is required");
        }
        Long candidateUserId = request.getCandidateUserId();

        TalentPool pool = talentPoolRepository.findByIdAndCompanyId(poolId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found"));

        if (pool.getStatus() != TalentPoolStatus.ACTIVE) {
            throw new BadRequestException("Cannot add candidates to an archived talent pool");
        }

        // Verify Candidate Eligibility & Privacy
        CandidateEligibility eligibility = evaluateCandidateEligibility(candidateUserId, companyId);
        if (!eligibility.isEligible()) {
            throw new BadRequestException("Candidate is not eligible for talent pool addition due to profile privacy preferences");
        }

        // Check if already active member
        Optional<TalentPoolMember> existing = talentPoolMemberRepository.findByPoolIdAndCandidateUserIdAndStatus(
                poolId, candidateUserId, MemberStatus.ACTIVE
        );
        if (existing.isPresent()) {
            throw new BadRequestException("Candidate is already an active member of this talent pool");
        }

        TalentPoolMember member = TalentPoolMember.builder()
                .pool(pool)
                .candidateUserId(candidateUserId)
                .companyId(companyId)
                .status(MemberStatus.ACTIVE)
                .inclusionReason(request.getInclusionReason() != null ? request.getInclusionReason().trim() : null)
                .source(request.getSource() != null ? request.getSource() : MemberSource.MANUAL)
                .addedByUserId(caller.getId())
                .build();

        TalentPoolMember savedMember = talentPoolMemberRepository.save(member);

        // Add tags if provided
        if (request.getTags() != null && !request.getTags().isEmpty()) {
            for (String tag : request.getTags()) {
                if (tag != null && !tag.trim().isBlank()) {
                    String cleanTag = tag.trim().toLowerCase();
                    TalentPoolMemberTag tagEntity = TalentPoolMemberTag.builder()
                            .member(savedMember)
                            .companyId(companyId)
                            .tagName(cleanTag)
                            .build();
                    talentPoolMemberTagRepository.save(tagEntity);
                }
            }
        }

        logActivity(companyId, poolId, caller.getId(), PoolActivityType.CANDIDATE_ADDED,
                "Added candidate ID " + candidateUserId + " to pool (Source: " + savedMember.getSource() + ")");

        return mapToMemberResponse(savedMember, caller.getName(), eligibility);
    }

    @Override
    @Transactional
    public void removeMemberFromPool(Long companyId, Long poolId, Long candidateUserId, User caller) {
        validateRecruiterAccess(companyId, caller);

        talentPoolRepository.findByIdAndCompanyId(poolId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found"));

        TalentPoolMember member = talentPoolMemberRepository.findByPoolIdAndCandidateUserIdAndStatus(
                poolId, candidateUserId, MemberStatus.ACTIVE
        ).orElseThrow(() -> new ResourceNotFoundException("Candidate is not an active member of this talent pool"));

        member.setStatus(MemberStatus.REMOVED);
        member.setRemovedAt(LocalDateTime.now());
        member.setRemovedByUserId(caller.getId());
        talentPoolMemberRepository.save(member);

        logActivity(companyId, poolId, caller.getId(), PoolActivityType.CANDIDATE_REMOVED,
                "Removed candidate ID " + candidateUserId + " from pool");
    }

    @Override
    @Transactional(readOnly = true)
    public List<TalentPoolMemberResponse> getPoolMembers(Long companyId, Long poolId, User caller) {
        validateRecruiterAccess(companyId, caller);

        talentPoolRepository.findByIdAndCompanyId(poolId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool not found"));

        List<TalentPoolMember> members = talentPoolMemberRepository.findByPoolIdAndStatusOrderByAddedAtDesc(
                poolId, MemberStatus.ACTIVE
        );

        return members.stream().map(m -> {
            CandidateEligibility eligibility = evaluateCandidateEligibility(m.getCandidateUserId(), companyId);
            String addedByName = resolveUserName(m.getAddedByUserId());
            return mapToMemberResponse(m, addedByName, eligibility);
        }).collect(Collectors.toList());
    }

    // =========================================================================
    // 3. MEMBER TAGS
    // =========================================================================

    @Override
    @Transactional
    public void addTagToMember(Long companyId, Long poolId, Long memberId, String tag, User caller) {
        validateRecruiterAccess(companyId, caller);

        if (tag == null || tag.trim().isBlank()) {
            throw new BadRequestException("Tag name cannot be blank");
        }
        String cleanTag = tag.trim().toLowerCase();

        TalentPoolMember member = talentPoolMemberRepository.findByIdAndCompanyId(memberId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool member not found"));

        if (!member.getPool().getId().equals(poolId)) {
            throw new BadRequestException("Member does not belong to specified talent pool");
        }

        Optional<TalentPoolMemberTag> existing = talentPoolMemberTagRepository.findByPoolMemberIdAndTagNameIgnoreCase(memberId, cleanTag);
        if (existing.isEmpty()) {
            TalentPoolMemberTag newTag = TalentPoolMemberTag.builder()
                    .member(member)
                    .companyId(companyId)
                    .tagName(cleanTag)
                    .build();
            talentPoolMemberTagRepository.save(newTag);
            logActivity(companyId, poolId, caller.getId(), PoolActivityType.TAG_ADDED,
                    "Added tag '" + cleanTag + "' to candidate ID " + member.getCandidateUserId());
        }
    }

    @Override
    @Transactional
    public void removeTagFromMember(Long companyId, Long poolId, Long memberId, String tag, User caller) {
        validateRecruiterAccess(companyId, caller);

        if (tag == null || tag.trim().isBlank()) {
            return;
        }
        String cleanTag = tag.trim().toLowerCase();

        TalentPoolMember member = talentPoolMemberRepository.findByIdAndCompanyId(memberId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Talent pool member not found"));

        if (!member.getPool().getId().equals(poolId)) {
            throw new BadRequestException("Member does not belong to specified talent pool");
        }

        talentPoolMemberTagRepository.deleteByPoolMemberIdAndTagNameIgnoreCase(memberId, cleanTag);
        logActivity(companyId, poolId, caller.getId(), PoolActivityType.TAG_REMOVED,
                "Removed tag '" + cleanTag + "' from candidate ID " + member.getCandidateUserId());
    }

    // =========================================================================
    // 4. CANDIDATE RECRUITER NOTES
    // =========================================================================

    @Override
    @Transactional
    public RecruiterCandidateNoteResponse addCandidateNote(Long companyId, Long candidateUserId, RecruiterCandidateNoteRequest request, User caller) {
        validateRecruiterAccess(companyId, caller);

        if (request == null || request.getNoteContent() == null || request.getNoteContent().trim().isBlank()) {
            throw new BadRequestException("Note content is required");
        }

        RecruiterCandidateNote note = RecruiterCandidateNote.builder()
                .companyId(companyId)
                .candidateUserId(candidateUserId)
                .poolId(request.getPoolId())
                .authorUserId(caller.getId())
                .noteContent(request.getNoteContent().trim())
                .visibility(request.getVisibility() != null ? request.getVisibility() : NoteVisibility.TEAM)
                .build();

        RecruiterCandidateNote saved = recruiterCandidateNoteRepository.save(note);
        if (request.getPoolId() != null) {
            logActivity(companyId, request.getPoolId(), caller.getId(), PoolActivityType.NOTE_ADDED,
                    "Added recruiter note for candidate ID " + candidateUserId);
        }

        return mapToNoteResponse(saved, caller.getName(), true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruiterCandidateNoteResponse> getCandidateNotes(Long companyId, Long candidateUserId, User caller) {
        validateRecruiterAccess(companyId, caller);

        List<RecruiterCandidateNote> notes = recruiterCandidateNoteRepository.findVisibleNotes(
                companyId, candidateUserId, caller.getId()
        );

        return notes.stream().map(n -> {
            String authorName = resolveUserName(n.getAuthorUserId());
            boolean canEdit = n.getAuthorUserId().equals(caller.getId());
            return mapToNoteResponse(n, authorName, canEdit);
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteCandidateNote(Long companyId, Long noteId, User caller) {
        validateRecruiterAccess(companyId, caller);

        RecruiterCandidateNote note = recruiterCandidateNoteRepository.findById(noteId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter note not found"));

        if (!note.getCompanyId().equals(companyId)) {
            throw new UnauthorizedException("Note does not belong to your company tenant");
        }

        if (!note.getAuthorUserId().equals(caller.getId())) {
            throw new UnauthorizedException("You can only delete your own recruiter notes");
        }

        recruiterCandidateNoteRepository.delete(note);
    }

    // =========================================================================
    // 5. SAVED CANDIDATE COHORTS (DYNAMIC & STATIC)
    // =========================================================================

    @Override
    @Transactional
    public SavedCohortResponse createCohort(Long companyId, CreateCohortRequest request, User caller) {
        validateRecruiterAccess(companyId, caller);

        if (request == null || request.getCohortName() == null || request.getCohortName().trim().isBlank()) {
            throw new BadRequestException("Cohort name is required");
        }

        // Gate advanced cohort creation via Feature Matrix
        long cohortCount = savedCandidateCohortRepository.countByCompanyIdAndStatus(companyId, TalentPoolStatus.ACTIVE);
        FeatureAccessEvaluationDto eval = featureEntitlementMatrixService.evaluateAccess(
                caller, "TALENT_POOLS_ADVANCED", companyId, null, cohortCount
        );
        if (!eval.isOverallAllowed()) {
            throw new BadRequestException(eval.getDenialReason() != null ? eval.getDenialReason() : "Saved candidate cohorts require a Pro or Enterprise subscription");
        }

        String criteriaJson = "{}";
        if (request.getCriteria() != null) {
            try {
                criteriaJson = objectMapper.writeValueAsString(request.getCriteria());
            } catch (JsonProcessingException e) {
                log.error("Failed to serialize cohort search criteria", e);
                criteriaJson = "{}";
            }
        }

        SavedCandidateCohort cohort = SavedCandidateCohort.builder()
                .companyId(companyId)
                .cohortName(request.getCohortName().trim())
                .description(request.getDescription() != null ? request.getDescription().trim() : null)
                .cohortType(request.getCohortType() != null ? request.getCohortType() : CohortType.DYNAMIC)
                .searchCriteriaJson(criteriaJson)
                .poolId(request.getPoolId())
                .sharingScope(request.getSharingScope() != null ? request.getSharingScope() : NoteVisibility.TEAM)
                .status(TalentPoolStatus.ACTIVE)
                .createdByUserId(caller.getId())
                .build();

        SavedCandidateCohort saved = savedCandidateCohortRepository.save(cohort);
        String poolName = (saved.getPoolId() != null) ? talentPoolRepository.findById(saved.getPoolId()).map(TalentPool::getName).orElse(null) : null;
        return mapToCohortResponse(saved, poolName, caller.getName());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SavedCohortResponse> getSavedCohorts(Long companyId, User caller) {
        validateRecruiterAccess(companyId, caller);

        List<SavedCandidateCohort> cohorts = savedCandidateCohortRepository.findByCompanyIdAndStatusOrderByUpdatedAtDesc(
                companyId, TalentPoolStatus.ACTIVE
        );

        return cohorts.stream().map(c -> {
            String poolName = (c.getPoolId() != null) ? talentPoolRepository.findById(c.getPoolId()).map(TalentPool::getName).orElse(null) : null;
            String authorName = resolveUserName(c.getCreatedByUserId());
            return mapToCohortResponse(c, poolName, authorName);
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CohortExecutionResultResponse executeCohort(Long companyId, Long cohortId, User caller) {
        validateRecruiterAccess(companyId, caller);

        SavedCandidateCohort cohort = savedCandidateCohortRepository.findByIdAndCompanyId(cohortId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved candidate cohort not found"));

        if (cohort.getStatus() != TalentPoolStatus.ACTIVE) {
            throw new BadRequestException("Cannot execute an archived cohort");
        }

        // Feature Entitlement Check
        FeatureAccessEvaluationDto eval = featureEntitlementMatrixService.evaluateAccess(
                caller, "TALENT_POOLS_ADVANCED", companyId, null, null
        );
        if (!eval.isOverallAllowed()) {
            throw new BadRequestException(eval.getDenialReason() != null ? eval.getDenialReason() : "Cohort execution requires an active Pro subscription");
        }

        List<CandidateRediscoveryResultDto> matchedCandidates;

        if (cohort.getCohortType() == CohortType.STATIC && cohort.getPoolId() != null) {
            // Static cohort: returns current active members of associated pool
            List<TalentPoolMember> members = talentPoolMemberRepository.findByPoolIdAndStatusOrderByAddedAtDesc(
                    cohort.getPoolId(), MemberStatus.ACTIVE
            );
            matchedCandidates = members.stream()
                    .map(m -> buildRediscoveryResult(m.getCandidateUserId(), companyId))
                    .filter(Objects::nonNull)
                    .collect(Collectors.toList());
        } else {
            // Dynamic cohort: execute criteria query
            CohortSearchCriteria criteria = parseCriteria(cohort.getSearchCriteriaJson());
            CandidateRediscoveryQueryRequest query = CandidateRediscoveryQueryRequest.builder()
                    .keywords(criteria.getKeywords())
                    .skills(criteria.getSkills())
                    .location(criteria.getLocation())
                    .workMode(criteria.getWorkMode())
                    .minYearsExperience(criteria.getMinYearsExperience())
                    .maxYearsExperience(criteria.getMaxYearsExperience())
                    .pastApplicationStatus(criteria.getPastApplicationOutcome())
                    .tag(criteria.getTag())
                    .page(0)
                    .size(100)
                    .build();
            matchedCandidates = rediscoverCandidates(companyId, query, caller);
        }

        return CohortExecutionResultResponse.builder()
                .cohortId(cohort.getId())
                .cohortName(cohort.getCohortName())
                .cohortType(cohort.getCohortType().name())
                .matchedCount(matchedCandidates.size())
                .candidates(matchedCandidates)
                .executedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public void archiveCohort(Long companyId, Long cohortId, User caller) {
        validateRecruiterAccess(companyId, caller);

        SavedCandidateCohort cohort = savedCandidateCohortRepository.findByIdAndCompanyId(cohortId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved cohort not found"));

        cohort.setStatus(TalentPoolStatus.ARCHIVED);
        savedCandidateCohortRepository.save(cohort);
    }

    // =========================================================================
    // 6. CANDIDATE REDISCOVERY & SEARCH (NO-AI, FULLY RULE-BASED)
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<CandidateRediscoveryResultDto> rediscoverCandidates(Long companyId, CandidateRediscoveryQueryRequest request, User caller) {
        validateRecruiterAccess(companyId, caller);

        // Fetch company past applicants + public candidates signaling recruiter interest
        Set<Long> candidateUserIds = new LinkedHashSet<>();

        // 1. Company applicants
        List<JobApplication> companyApps = jobApplicationRepository.findByCompanyId(companyId);
        for (JobApplication app : companyApps) {
            if (app.getUser() != null) {
                candidateUserIds.add(app.getUser().getId());
            }
        }

        // 2. Candidates with open recruiter signal
        List<UserProfilePrivacy> openPrivacies = userProfilePrivacyRepository.findAll().stream()
                .filter(p -> p.getVisibilityMode() != ProfileVisibilityMode.PRIVATE && p.isRecruiterSignal())
                .collect(Collectors.toList());
        for (UserProfilePrivacy priv : openPrivacies) {
            if (priv.getUser() != null) {
                candidateUserIds.add(priv.getUser().getId());
            }
        }

        // Exclude specific pool members if requested
        if (request.getExcludePoolId() != null) {
            List<TalentPoolMember> poolMembers = talentPoolMemberRepository.findByPoolIdAndStatusOrderByAddedAtDesc(
                    request.getExcludePoolId(), MemberStatus.ACTIVE
            );
            Set<Long> excludedIds = poolMembers.stream().map(TalentPoolMember::getCandidateUserId).collect(Collectors.toSet());
            candidateUserIds.removeAll(excludedIds);
        }

        // Build CandidateRediscoveryResultDto and apply deterministic filters
        List<CandidateRediscoveryResultDto> results = new ArrayList<>();
        for (Long uid : candidateUserIds) {
            CandidateRediscoveryResultDto dto = buildRediscoveryResult(uid, companyId);
            if (dto == null) continue;

            // Apply filter criteria
            if (!matchesFilter(dto, request, companyId)) {
                continue;
            }

            results.add(dto);
        }

        // Sorting: Prioritize past applicants with recent engagement, then alphabetical
        results.sort((a, b) -> {
            if (a.getPastApplicationsCount() > 0 && b.getPastApplicationsCount() == 0) return -1;
            if (b.getPastApplicationsCount() > 0 && a.getPastApplicationsCount() == 0) return 1;
            return a.getFullName().compareToIgnoreCase(b.getFullName());
        });

        int page = (request.getPage() != null && request.getPage() >= 0) ? request.getPage() : 0;
        int size = (request.getSize() != null && request.getSize() > 0) ? request.getSize() : 20;
        int fromIndex = Math.min(page * size, results.size());
        int toIndex = Math.min(fromIndex + size, results.size());

        return results.subList(fromIndex, toIndex);
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private void validateRecruiterAccess(Long companyId, User caller) {
        if (caller == null) {
            throw new UnauthorizedException("Authentication required");
        }
        if (caller.getRole() == Role.ADMIN || caller.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(caller.getId(), companyId)
                .orElseThrow(() -> new UnauthorizedException("User is not a member of company " + companyId));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new UnauthorizedException("User membership in company is not active");
        }

        CompanyRole role = member.getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN &&
            role != CompanyRole.RECRUITER && role != CompanyRole.HIRING_MANAGER) {
            throw new UnauthorizedException("User lacks recruiter or hiring manager permissions for talent pools");
        }
    }

    private CandidateEligibility evaluateCandidateEligibility(Long candidateUserId, Long companyId) {
        boolean hasPastApplication = jobApplicationRepository.existsByUserIdAndCompanyId(candidateUserId, companyId);

        Optional<UserProfilePrivacy> privacyOpt = userProfilePrivacyRepository.findByUserId(candidateUserId);
        boolean privacyAllows = privacyOpt.map(p ->
                p.getVisibilityMode() != ProfileVisibilityMode.PRIVATE && p.isRecruiterSignal()
        ).orElse(true);

        boolean eligible = hasPastApplication || privacyAllows;

        boolean showEmail = hasPastApplication || privacyOpt.map(UserProfilePrivacy::isShowEmail).orElse(false);
        boolean showPhone = hasPastApplication || privacyOpt.map(UserProfilePrivacy::isShowPhone).orElse(false);
        boolean showResumes = hasPastApplication || privacyOpt.map(UserProfilePrivacy::isShowResumes).orElse(false);

        return new CandidateEligibility(eligible, hasPastApplication, showEmail, showPhone, showResumes);
    }

    private CandidateRediscoveryResultDto buildRediscoveryResult(Long candidateUserId, Long companyId) {
        CandidateEligibility eligibility = evaluateCandidateEligibility(candidateUserId, companyId);
        if (!eligibility.isEligible()) {
            return null;
        }

        User user = userRepository.findById(candidateUserId).orElse(null);
        if (user == null) return null;

        Optional<UserProfile> profileOpt = userProfileRepository.findByUserId(candidateUserId);
        String fullName = resolveDisplayName(user, profileOpt.orElse(null));
        String headline = profileOpt.map(UserProfile::getHeadline).orElse("Talent Candidate");
        String location = profileOpt.map(p -> {
            StringBuilder sb = new StringBuilder();
            if (p.getCity() != null && !p.getCity().isBlank()) sb.append(p.getCity());
            if (p.getCountry() != null && !p.getCountry().isBlank()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(p.getCountry());
            }
            return sb.length() > 0 ? sb.toString() : "Not specified";
        }).orElse("Not specified");

        List<String> skills = userSkillRepository.findByUserIdWithSkill(candidateUserId).stream()
                .map(us -> us.getSkill() != null ? us.getSkill().getName() : "")
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());

        int yearsExp = calculateYearsOfExperience(candidateUserId);
        String currentCompany = profileOpt.map(UserProfile::getCurrentPosition).orElse("Independent");

        // Past applications at this company
        List<JobApplication> apps = jobApplicationRepository.findByUserIdAndCompanyIdOrderByCreatedAtDesc(candidateUserId, companyId);
        int appCount = apps.size();
        String lastJobTitle = null;
        LocalDateTime lastAppDate = null;
        String lastAppStatus = null;
        if (!apps.isEmpty()) {
            JobApplication latest = apps.get(0);
            lastJobTitle = latest.getJobTitle();
            lastAppDate = latest.getCreatedAt();
            lastAppStatus = latest.getStatus() != null ? latest.getStatus().name() : null;
        }

        // Talent pools this candidate is already in for this company
        List<TalentPoolMember> poolMemberships = talentPoolMemberRepository.findByCompanyIdAndCandidateUserIdAndStatus(
                companyId, candidateUserId, MemberStatus.ACTIVE
        );
        List<String> poolNames = poolMemberships.stream()
                .map(m -> m.getPool().getName())
                .collect(Collectors.toList());

        String email = eligibility.isShowEmail() ? user.getEmail() : maskString(user.getEmail());

        return CandidateRediscoveryResultDto.builder()
                .candidateUserId(candidateUserId)
                .fullName(fullName)
                .headline(headline)
                .location(location)
                .skills(skills)
                .yearsOfExperience(yearsExp)
                .currentCompany(currentCompany)
                .pastApplicationsCount(appCount)
                .lastAppliedJobTitle(lastJobTitle)
                .lastAppliedDate(lastAppDate)
                .lastApplicationStatus(lastAppStatus)
                .isEligibleForRediscovery(true)
                .contactMasked(!eligibility.isShowEmail())
                .resumeMasked(!eligibility.isShowResumes())
                .email(email)
                .existingPoolNames(poolNames)
                .build();
    }

    private boolean matchesFilter(CandidateRediscoveryResultDto dto, CandidateRediscoveryQueryRequest req, Long companyId) {
        // Keyword filter
        if (req.getKeywords() != null && !req.getKeywords().trim().isBlank()) {
            String kw = req.getKeywords().trim().toLowerCase();
            boolean matchName = dto.getFullName().toLowerCase().contains(kw);
            boolean matchHeadline = dto.getHeadline() != null && dto.getHeadline().toLowerCase().contains(kw);
            boolean matchCompany = dto.getCurrentCompany() != null && dto.getCurrentCompany().toLowerCase().contains(kw);
            boolean matchSkills = dto.getSkills() != null && dto.getSkills().stream().anyMatch(s -> s.toLowerCase().contains(kw));
            if (!matchName && !matchHeadline && !matchCompany && !matchSkills) {
                return false;
            }
        }

        // Location filter
        if (req.getLocation() != null && !req.getLocation().trim().isBlank()) {
            String loc = req.getLocation().trim().toLowerCase();
            if (dto.getLocation() == null || !dto.getLocation().toLowerCase().contains(loc)) {
                return false;
            }
        }

        // Skills filter
        if (req.getSkills() != null && !req.getSkills().isEmpty()) {
            Set<String> candSkillsLower = dto.getSkills().stream().map(String::toLowerCase).collect(Collectors.toSet());
            for (String required : req.getSkills()) {
                if (required != null && !required.trim().isBlank()) {
                    if (!candSkillsLower.contains(required.trim().toLowerCase())) {
                        return false;
                    }
                }
            }
        }

        // Experience filter
        if (req.getMinYearsExperience() != null && dto.getYearsOfExperience() != null) {
            if (dto.getYearsOfExperience() < req.getMinYearsExperience()) return false;
        }
        if (req.getMaxYearsExperience() != null && dto.getYearsOfExperience() != null) {
            if (dto.getYearsOfExperience() > req.getMaxYearsExperience()) return false;
        }

        // Past application status filter
        if (req.getPastApplicationStatus() != null && !req.getPastApplicationStatus().isBlank()) {
            String targetStatus = req.getPastApplicationStatus().trim();
            if ("ANY".equalsIgnoreCase(targetStatus)) {
                if (dto.getPastApplicationsCount() == 0) return false;
            } else if ("NONE".equalsIgnoreCase(targetStatus)) {
                if (dto.getPastApplicationsCount() > 0) return false;
            } else {
                if (dto.getLastApplicationStatus() == null || !dto.getLastApplicationStatus().equalsIgnoreCase(targetStatus)) {
                    return false;
                }
            }
        }

        // Tag filter across member tags for this candidate
        if (req.getTag() != null && !req.getTag().trim().isBlank()) {
            String cleanTag = req.getTag().trim().toLowerCase();
            List<TalentPoolMemberTag> tags = talentPoolMemberTagRepository.findByCompanyIdAndTagNameIgnoreCase(companyId, cleanTag);
            boolean hasCandidate = tags.stream().anyMatch(t -> t.getMember().getCandidateUserId().equals(dto.getCandidateUserId()));
            if (!hasCandidate) return false;
        }

        return true;
    }

    private int calculateYearsOfExperience(Long userId) {
        return userExperienceRepository.findByUserIdOrderByStartYearDesc(userId).stream()
                .mapToInt(e -> {
                    int start = e.getStartYear() != null ? e.getStartYear() : 0;
                    int end = e.getEndYear() != null ? e.getEndYear() : LocalDateTime.now().getYear();
                    return Math.max(0, end - start);
                }).sum();
    }

    private String resolveDisplayName(User user, UserProfile profile) {
        if (profile != null && profile.getFirstName() != null && !profile.getFirstName().isBlank()) {
            return (profile.getFirstName() + " " + (profile.getLastName() != null ? profile.getLastName() : "")).trim();
        }
        if (user.getName() != null && !user.getName().isBlank()) {
            return user.getName().trim();
        }
        if (user.getFirstName() != null && !user.getFirstName().isBlank()) {
            return (user.getFirstName() + " " + (user.getLastName() != null ? user.getLastName() : "")).trim();
        }
        return "Candidate #" + user.getId();
    }

    private String resolveUserName(Long userId) {
        if (userId == null) return "System";
        return userRepository.findById(userId)
                .map(u -> (u.getName() != null && !u.getName().isBlank()) ? u.getName() : u.getEmail())
                .orElse("User #" + userId);
    }

    private String maskString(String val) {
        if (val == null || val.isBlank()) return "Masked";
        int atIdx = val.indexOf('@');
        if (atIdx > 1) {
            return val.charAt(0) + "***" + val.substring(atIdx);
        }
        return val.length() > 3 ? val.substring(0, 2) + "***" : "***";
    }

    private void logActivity(Long companyId, Long poolId, Long actorUserId, PoolActivityType type, String details) {
        try {
            TalentPoolActivityLog activity = TalentPoolActivityLog.builder()
                    .companyId(companyId)
                    .poolId(poolId)
                    .actorUserId(actorUserId)
                    .activityType(type)
                    .details(details)
                    .build();
            talentPoolActivityLogRepository.save(activity);
        } catch (Exception e) {
            log.warn("Failed to save talent pool activity log", e);
        }
    }

    private CohortSearchCriteria parseCriteria(String json) {
        if (json == null || json.isBlank()) return new CohortSearchCriteria();
        try {
            return objectMapper.readValue(json, CohortSearchCriteria.class);
        } catch (Exception e) {
            log.warn("Could not deserialize cohort search criteria: {}", json);
            return new CohortSearchCriteria();
        }
    }

    private TalentPoolResponse mapToPoolResponse(TalentPool pool, long memberCount, String creatorName) {
        return TalentPoolResponse.builder()
                .id(pool.getId())
                .companyId(pool.getCompanyId())
                .name(pool.getName())
                .description(pool.getDescription())
                .category(pool.getCategory())
                .sharingScope(pool.getSharingScope().name())
                .status(pool.getStatus().name())
                .memberCount(memberCount)
                .createdByUserId(pool.getCreatedByUserId())
                .createdByName(creatorName)
                .createdAt(pool.getCreatedAt())
                .updatedAt(pool.getUpdatedAt())
                .build();
    }

    private TalentPoolMemberResponse mapToMemberResponse(TalentPoolMember member, String addedByName, CandidateEligibility eligibility) {
        User user = userRepository.findById(member.getCandidateUserId()).orElse(null);
        Optional<UserProfile> profile = userProfileRepository.findByUserId(member.getCandidateUserId());

        String name = user != null ? resolveDisplayName(user, profile.orElse(null)) : "Candidate #" + member.getCandidateUserId();
        String headline = profile.map(UserProfile::getHeadline).orElse("Talent Candidate");
        String location = profile.map(p -> {
            StringBuilder sb = new StringBuilder();
            if (p.getCity() != null && !p.getCity().isBlank()) sb.append(p.getCity());
            if (p.getCountry() != null && !p.getCountry().isBlank()) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(p.getCountry());
            }
            return sb.length() > 0 ? sb.toString() : "Not specified";
        }).orElse("Not specified");

        String email = eligibility.isShowEmail() && user != null ? user.getEmail() : maskString(user != null ? user.getEmail() : null);
        String phone = eligibility.isShowPhone() ? profile.map(UserProfile::getPhone).orElse(null) : "Masked";

        boolean hasResume = false;
        String resumeUrl = null;
        if (eligibility.isShowResumes()) {
            Optional<UserDocument> primaryDoc = userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(member.getCandidateUserId());
            if (primaryDoc.isPresent()) {
                hasResume = true;
                resumeUrl = primaryDoc.get().getStorageReference();
            }
        }

        List<String> tags = talentPoolMemberTagRepository.findByPoolMemberId(member.getId()).stream()
                .map(TalentPoolMemberTag::getTagName)
                .collect(Collectors.toList());

        int noteCount = recruiterCandidateNoteRepository.findByCompanyIdAndCandidateUserIdOrderByCreatedAtDesc(
                member.getCompanyId(), member.getCandidateUserId()
        ).size();

        return TalentPoolMemberResponse.builder()
                .id(member.getId())
                .poolId(member.getPool().getId())
                .candidateUserId(member.getCandidateUserId())
                .candidateName(name)
                .candidateHeadline(headline)
                .candidateLocation(location)
                .email(email)
                .phone(phone)
                .contactMasked(!eligibility.isShowEmail())
                .hasResume(hasResume)
                .resumeUrl(resumeUrl)
                .status(member.getStatus().name())
                .inclusionReason(member.getInclusionReason())
                .source(member.getSource() != null ? member.getSource().name() : "MANUAL")
                .tags(tags)
                .notesCount(noteCount)
                .addedByUserId(member.getAddedByUserId())
                .addedByName(addedByName)
                .addedAt(member.getAddedAt())
                .build();
    }

    private RecruiterCandidateNoteResponse mapToNoteResponse(RecruiterCandidateNote note, String authorName, boolean canEdit) {
        return RecruiterCandidateNoteResponse.builder()
                .id(note.getId())
                .candidateUserId(note.getCandidateUserId())
                .poolId(note.getPoolId())
                .authorUserId(note.getAuthorUserId())
                .authorName(authorName)
                .noteContent(note.getNoteContent())
                .visibility(note.getVisibility().name())
                .createdAt(note.getCreatedAt())
                .canEdit(canEdit)
                .build();
    }

    private SavedCohortResponse mapToCohortResponse(SavedCandidateCohort cohort, String poolName, String authorName) {
        CohortSearchCriteria criteria = parseCriteria(cohort.getSearchCriteriaJson());
        return SavedCohortResponse.builder()
                .id(cohort.getId())
                .companyId(cohort.getCompanyId())
                .cohortName(cohort.getCohortName())
                .description(cohort.getDescription())
                .cohortType(cohort.getCohortType().name())
                .criteria(criteria)
                .poolId(cohort.getPoolId())
                .poolName(poolName)
                .sharingScope(cohort.getSharingScope().name())
                .status(cohort.getStatus().name())
                .createdByUserId(cohort.getCreatedByUserId())
                .createdByName(authorName)
                .createdAt(cohort.getCreatedAt())
                .updatedAt(cohort.getUpdatedAt())
                .build();
    }

    private TalentPoolActivityLogResponse mapToActivityResponse(TalentPoolActivityLog log) {
        return TalentPoolActivityLogResponse.builder()
                .id(log.getId())
                .poolId(log.getPoolId())
                .actorUserId(log.getActorUserId())
                .actorName(resolveUserName(log.getActorUserId()))
                .activityType(log.getActivityType().name())
                .details(log.getDetails())
                .createdAt(log.getCreatedAt())
                .build();
    }

    private static class CandidateEligibility {
        private final boolean eligible;
        private final boolean pastApplicant;
        private final boolean showEmail;
        private final boolean showPhone;
        private final boolean showResumes;

        public CandidateEligibility(boolean eligible, boolean pastApplicant, boolean showEmail, boolean showPhone, boolean showResumes) {
            this.eligible = eligible;
            this.pastApplicant = pastApplicant;
            this.showEmail = showEmail;
            this.showPhone = showPhone;
            this.showResumes = showResumes;
        }

        public boolean isEligible() { return eligible; }
        public boolean isPastApplicant() { return pastApplicant; }
        public boolean isShowEmail() { return showEmail; }
        public boolean isShowPhone() { return showPhone; }
        public boolean isShowResumes() { return showResumes; }
    }
}
