package com.hyrrapp.modules.evaluation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.enforcement.annotation.RequireRecruitmentEntitlement;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.evaluation.dto.ScorecardRequest;
import com.hyrrapp.modules.evaluation.dto.ScorecardResponse;
import com.hyrrapp.modules.evaluation.entity.ScorecardStatus;
import com.hyrrapp.modules.evaluation.service.ScorecardService;
import com.hyrrapp.modules.interview.enums.InterviewRoundType;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/scorecards")
@RequireRecruitmentEntitlement(value = "INTERVIEW_EVALUATION_SCORECARDS", companyIdParam = "headerCompanyId")
@RequiredArgsConstructor
@Slf4j
public class ScorecardController {

    private final ScorecardService scorecardService;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;

    @PostMapping
    public ResponseEntity<ApiResponse<ScorecardResponse>> createScorecard(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @Valid @RequestBody ScorecardRequest request) {

        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        ScorecardResponse response = scorecardService.createDraftScorecard(request, companyId, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Scorecard draft created successfully", response));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ScorecardResponse>> updateScorecard(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id,
            @Valid @RequestBody ScorecardRequest request) {

        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        ScorecardResponse response = scorecardService.updateDraftScorecard(id, request, companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Scorecard updated successfully", response));
    }

    @PostMapping("/{id}/publish")
    public ResponseEntity<ApiResponse<ScorecardResponse>> publishScorecard(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id) {

        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        ScorecardResponse response = scorecardService.publishScorecard(id, companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Scorecard published successfully", response));
    }

    @PostMapping("/{id}/archive")
    public ResponseEntity<ApiResponse<ScorecardResponse>> archiveScorecard(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id) {

        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        Long userId = getUserId(principal);
        ScorecardResponse response = scorecardService.archiveScorecard(id, companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Scorecard archived successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ScorecardResponse>> getScorecard(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @PathVariable Long id) {

        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        ScorecardResponse response = scorecardService.getScorecardById(id, companyId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ScorecardResponse>>> listScorecards(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestHeader(value = "X-Company-Id", required = false) Long headerCompanyId,
            @RequestParam(required = false) ScorecardStatus status,
            @RequestParam(required = false) InterviewRoundType roundType) {

        Long companyId = resolveUserCompanyId(principal, headerCompanyId);
        List<ScorecardResponse> responses = scorecardService.listScorecards(companyId, status, roundType);
        return ResponseEntity.ok(ApiResponse.success(responses));
    }

    private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

        if (user.getRole() == Role.USER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Candidates cannot access scorecards");
        }

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            if (explicitCompanyId != null) return explicitCompanyId;
            return companyRepository.findAll().stream().map(Company::getId).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No company found"));
        }

        if (explicitCompanyId != null) {
            boolean hasAccess = user.getCompanyMembers().stream()
                    .anyMatch(m -> m.getCompany() != null && explicitCompanyId.equals(m.getCompany().getId()));
            if (!hasAccess) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User does not have access to company id " + explicitCompanyId);
            }
            return explicitCompanyId;
        }

        return user.getCompanyMembers().stream()
                .filter(m -> m.getCompany() != null)
                .map(m -> m.getCompany().getId())
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User does not belong to any active company"));
    }

    private Long getUserId(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(principal.getUsername())
                .map(User::getId)
                .orElseThrow(() -> new UnauthorizedException("User not found"));
    }
}
