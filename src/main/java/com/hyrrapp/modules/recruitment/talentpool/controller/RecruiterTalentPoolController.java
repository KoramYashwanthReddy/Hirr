package com.hyrrapp.modules.recruitment.talentpool.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.talentpool.dto.*;
import com.hyrrapp.modules.recruitment.talentpool.service.RecruiterTalentPoolService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/recruiter")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class RecruiterTalentPoolController {

    private final RecruiterTalentPoolService talentPoolService;
    private final UserRepository userRepository;

    private User resolveCaller(UserPrincipal principal) {
        if (principal != null && principal.getId() != null) {
            return userRepository.findById(principal.getId())
                    .orElseThrow(() -> new UnauthorizedException("Authenticated user record not found"));
        }
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getName() != null && !auth.getName().isBlank()) {
            return userRepository.findByEmail(auth.getName().trim().toLowerCase())
                    .orElseThrow(() -> new UnauthorizedException("Authenticated user not found for " + auth.getName()));
        }
        throw new UnauthorizedException("Authentication principal required");
    }

    // =========================================================================
    // 1. TALENT POOLS
    // =========================================================================

    @PostMapping("/talent-pools")
    public ResponseEntity<ApiResponse<TalentPoolResponse>> createPool(
            @RequestParam Long companyId,
            @Valid @RequestBody TalentPoolCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        TalentPoolResponse response = talentPoolService.createPool(companyId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Talent pool created successfully", response));
    }

    @GetMapping("/talent-pools")
    public ResponseEntity<ApiResponse<List<TalentPoolResponse>>> getPools(
            @RequestParam Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<TalentPoolResponse> pools = talentPoolService.getPools(companyId, caller);
        return ResponseEntity.ok(ApiResponse.success("Talent pools retrieved successfully", pools));
    }

    @GetMapping("/talent-pools/{poolId}")
    public ResponseEntity<ApiResponse<TalentPoolDetailResponse>> getPoolDetail(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        TalentPoolDetailResponse detail = talentPoolService.getPoolDetail(companyId, poolId, caller);
        return ResponseEntity.ok(ApiResponse.success("Talent pool detail retrieved successfully", detail));
    }

    @PutMapping("/talent-pools/{poolId}")
    public ResponseEntity<ApiResponse<TalentPoolResponse>> updatePool(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @Valid @RequestBody TalentPoolUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        TalentPoolResponse response = talentPoolService.updatePool(companyId, poolId, request, caller);
        return ResponseEntity.ok(ApiResponse.success("Talent pool updated successfully", response));
    }

    @DeleteMapping("/talent-pools/{poolId}")
    public ResponseEntity<ApiResponse<Void>> archivePool(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        talentPoolService.archivePool(companyId, poolId, caller);
        return ResponseEntity.ok(ApiResponse.success("Talent pool archived successfully", null));
    }

    // =========================================================================
    // 2. POOL MEMBERS
    // =========================================================================

    @PostMapping("/talent-pools/{poolId}/members")
    public ResponseEntity<ApiResponse<TalentPoolMemberResponse>> addMember(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @Valid @RequestBody AddPoolMemberRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        TalentPoolMemberResponse member = talentPoolService.addMemberToPool(companyId, poolId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Candidate added to talent pool successfully", member));
    }

    @DeleteMapping("/talent-pools/{poolId}/members/{candidateUserId}")
    public ResponseEntity<ApiResponse<Void>> removeMember(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @PathVariable Long candidateUserId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        talentPoolService.removeMemberFromPool(companyId, poolId, candidateUserId, caller);
        return ResponseEntity.ok(ApiResponse.success("Candidate removed from talent pool successfully", null));
    }

    @GetMapping("/talent-pools/{poolId}/members")
    public ResponseEntity<ApiResponse<List<TalentPoolMemberResponse>>> getMembers(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<TalentPoolMemberResponse> members = talentPoolService.getPoolMembers(companyId, poolId, caller);
        return ResponseEntity.ok(ApiResponse.success("Talent pool members retrieved successfully", members));
    }

    // =========================================================================
    // 3. MEMBER TAGS
    // =========================================================================

    @PostMapping("/talent-pools/{poolId}/members/{memberId}/tags")
    public ResponseEntity<ApiResponse<Void>> addTag(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @PathVariable Long memberId,
            @RequestParam String tag,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        talentPoolService.addTagToMember(companyId, poolId, memberId, tag, caller);
        return ResponseEntity.ok(ApiResponse.success("Tag added to candidate successfully", null));
    }

    @DeleteMapping("/talent-pools/{poolId}/members/{memberId}/tags")
    public ResponseEntity<ApiResponse<Void>> removeTag(
            @RequestParam Long companyId,
            @PathVariable Long poolId,
            @PathVariable Long memberId,
            @RequestParam String tag,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        talentPoolService.removeTagFromMember(companyId, poolId, memberId, tag, caller);
        return ResponseEntity.ok(ApiResponse.success("Tag removed from candidate successfully", null));
    }

    // =========================================================================
    // 4. CANDIDATE RECRUITER NOTES
    // =========================================================================

    @PostMapping("/talent-pools/candidates/{candidateUserId}/notes")
    public ResponseEntity<ApiResponse<RecruiterCandidateNoteResponse>> addNote(
            @RequestParam Long companyId,
            @PathVariable Long candidateUserId,
            @Valid @RequestBody RecruiterCandidateNoteRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        RecruiterCandidateNoteResponse note = talentPoolService.addCandidateNote(companyId, candidateUserId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Recruiter note added successfully", note));
    }

    @GetMapping("/talent-pools/candidates/{candidateUserId}/notes")
    public ResponseEntity<ApiResponse<List<RecruiterCandidateNoteResponse>>> getNotes(
            @RequestParam Long companyId,
            @PathVariable Long candidateUserId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<RecruiterCandidateNoteResponse> notes = talentPoolService.getCandidateNotes(companyId, candidateUserId, caller);
        return ResponseEntity.ok(ApiResponse.success("Recruiter notes retrieved successfully", notes));
    }

    @DeleteMapping("/talent-pools/notes/{noteId}")
    public ResponseEntity<ApiResponse<Void>> deleteNote(
            @RequestParam Long companyId,
            @PathVariable Long noteId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        talentPoolService.deleteCandidateNote(companyId, noteId, caller);
        return ResponseEntity.ok(ApiResponse.success("Recruiter note deleted successfully", null));
    }

    // =========================================================================
    // 5. SAVED CANDIDATE COHORTS
    // =========================================================================

    @PostMapping("/cohorts")
    public ResponseEntity<ApiResponse<SavedCohortResponse>> createCohort(
            @RequestParam Long companyId,
            @Valid @RequestBody CreateCohortRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        SavedCohortResponse cohort = talentPoolService.createCohort(companyId, request, caller);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Saved candidate cohort created successfully", cohort));
    }

    @GetMapping("/cohorts")
    public ResponseEntity<ApiResponse<List<SavedCohortResponse>>> getCohorts(
            @RequestParam Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        List<SavedCohortResponse> cohorts = talentPoolService.getSavedCohorts(companyId, caller);
        return ResponseEntity.ok(ApiResponse.success("Saved cohorts retrieved successfully", cohorts));
    }

    @PostMapping("/cohorts/{cohortId}/execute")
    public ResponseEntity<ApiResponse<CohortExecutionResultResponse>> executeCohort(
            @RequestParam Long companyId,
            @PathVariable Long cohortId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        CohortExecutionResultResponse result = talentPoolService.executeCohort(companyId, cohortId, caller);
        return ResponseEntity.ok(ApiResponse.success("Cohort executed successfully", result));
    }

    @DeleteMapping("/cohorts/{cohortId}")
    public ResponseEntity<ApiResponse<Void>> archiveCohort(
            @RequestParam Long companyId,
            @PathVariable Long cohortId,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        talentPoolService.archiveCohort(companyId, cohortId, caller);
        return ResponseEntity.ok(ApiResponse.success("Saved cohort archived successfully", null));
    }

    // =========================================================================
    // 6. CANDIDATE REDISCOVERY SEARCH
    // =========================================================================

    @PostMapping("/rediscovery/search")
    public ResponseEntity<ApiResponse<List<CandidateRediscoveryResultDto>>> rediscoverCandidates(
            @RequestParam Long companyId,
            @RequestBody(required = false) CandidateRediscoveryQueryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        User caller = resolveCaller(principal);
        CandidateRediscoveryQueryRequest safeRequest = request != null ? request : new CandidateRediscoveryQueryRequest();
        List<CandidateRediscoveryResultDto> results = talentPoolService.rediscoverCandidates(companyId, safeRequest, caller);
        return ResponseEntity.ok(ApiResponse.success("Candidate rediscovery completed successfully", results));
    }
}

