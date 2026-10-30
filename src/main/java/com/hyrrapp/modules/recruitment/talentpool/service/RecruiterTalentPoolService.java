package com.hyrrapp.modules.recruitment.talentpool.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.recruitment.talentpool.dto.*;

import java.util.List;

public interface RecruiterTalentPoolService {

    // 1. Talent Pool Lifecycle
    TalentPoolResponse createPool(Long companyId, TalentPoolCreateRequest request, User caller);

    List<TalentPoolResponse> getPools(Long companyId, User caller);

    TalentPoolDetailResponse getPoolDetail(Long companyId, Long poolId, User caller);

    TalentPoolResponse updatePool(Long companyId, Long poolId, TalentPoolUpdateRequest request, User caller);

    void archivePool(Long companyId, Long poolId, User caller);

    // 2. Pool Membership
    TalentPoolMemberResponse addMemberToPool(Long companyId, Long poolId, AddPoolMemberRequest request, User caller);

    void removeMemberFromPool(Long companyId, Long poolId, Long candidateUserId, User caller);

    List<TalentPoolMemberResponse> getPoolMembers(Long companyId, Long poolId, User caller);

    // 3. Member Tags
    void addTagToMember(Long companyId, Long poolId, Long memberId, String tag, User caller);

    void removeTagFromMember(Long companyId, Long poolId, Long memberId, String tag, User caller);

    // 4. Candidate Notes
    RecruiterCandidateNoteResponse addCandidateNote(Long companyId, Long candidateUserId, RecruiterCandidateNoteRequest request, User caller);

    List<RecruiterCandidateNoteResponse> getCandidateNotes(Long companyId, Long candidateUserId, User caller);

    void deleteCandidateNote(Long companyId, Long noteId, User caller);

    // 5. Saved Cohorts
    SavedCohortResponse createCohort(Long companyId, CreateCohortRequest request, User caller);

    List<SavedCohortResponse> getSavedCohorts(Long companyId, User caller);

    CohortExecutionResultResponse executeCohort(Long companyId, Long cohortId, User caller);

    void archiveCohort(Long companyId, Long cohortId, User caller);

    // 6. Candidate Rediscovery Query
    List<CandidateRediscoveryResultDto> rediscoverCandidates(Long companyId, CandidateRediscoveryQueryRequest request, User caller);
}

