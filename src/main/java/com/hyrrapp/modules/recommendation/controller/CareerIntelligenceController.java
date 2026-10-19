package com.hyrrapp.modules.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.UserSkillDto;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillCreateRequest;
import com.hyrrapp.modules.recommendation.dto.request.UserSkillUpdateRequest;
import com.hyrrapp.modules.recommendation.dto.response.CareerIntelligenceSummaryDto;
import com.hyrrapp.modules.recommendation.dto.response.SkillMatchResultDto;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.CareerIntelligenceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller providing career intelligence signals, skill management,
 * and deterministic skill-to-job matching for the HirrApp Recommendation Engine.
 */
@RestController
@RequestMapping("/api/v1/recommendations/career-intelligence")
@RequiredArgsConstructor
@Slf4j
public class CareerIntelligenceController {

    private final CareerIntelligenceService careerIntelligenceService;
    private final RecommendationSecurityValidator securityValidator;

    /**
     * Retrieves the authenticated user's unified career intelligence summary.
     */
    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CareerIntelligenceSummaryDto>> getMyCareerSummary(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        securityValidator.assertUserNotAdmin(principal);
        CareerIntelligenceSummaryDto summary = careerIntelligenceService.getCareerIntelligenceSummary(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    /**
     * Retrieves all recorded skills for the authenticated user.
     */
    @GetMapping("/skills")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<UserSkillDto>>> getMySkills(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        securityValidator.assertUserNotAdmin(principal);
        List<UserSkillDto> skills = careerIntelligenceService.getUserSkills(principal.getId());
        return ResponseEntity.ok(ApiResponse.success(skills));
    }

    /**
     * Adds a canonical skill to the authenticated user's profile.
     */
    @PostMapping("/skills")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserSkillDto>> addSkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody UserSkillCreateRequest request
    ) {
        securityValidator.assertUserNotAdmin(principal);
        UserSkillDto created = careerIntelligenceService.addSkill(principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Skill added successfully to profile", created));
    }

    /**
     * Updates proficiency, experience years, or primary flag for a user's skill.
     */
    @PutMapping("/skills/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<UserSkillDto>> updateSkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("id") Long userSkillId,
            @Valid @RequestBody UserSkillUpdateRequest request
    ) {
        securityValidator.assertUserNotAdmin(principal);
        UserSkillDto updated = careerIntelligenceService.updateSkill(principal.getId(), userSkillId, request);
        return ResponseEntity.ok(ApiResponse.success("Skill updated successfully", updated));
    }

    /**
     * Removes a skill from the authenticated user's profile.
     */
    @DeleteMapping("/skills/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> removeSkill(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("id") Long userSkillId
    ) {
        securityValidator.assertUserNotAdmin(principal);
        careerIntelligenceService.removeSkill(principal.getId(), userSkillId);
        return ResponseEntity.ok(ApiResponse.success("Skill removed successfully", null));
    }

    /**
     * Performs deterministic skill matching against a specified job posting.
     */
    @GetMapping("/jobs/{jobId}/match")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SkillMatchResultDto>> matchSkillsForJob(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("jobId") Long jobId
    ) {
        securityValidator.assertUserNotAdmin(principal);
        SkillMatchResultDto matchResult = careerIntelligenceService.matchSkillsToJob(principal.getId(), jobId);
        return ResponseEntity.ok(ApiResponse.success(matchResult));
    }
}
