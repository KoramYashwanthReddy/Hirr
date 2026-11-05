package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.skillmatching.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API Controller for Module 66: Recruitment-Specific Skill Matching Engine.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/skill-matching")
@RequiredArgsConstructor
public class SkillMatchingController {

    private final RecruitmentSkillMatchingService skillMatchingService;

    /**
     * Evaluates skill matching between an authorized job and candidate.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<SkillMatchResponseDto>> evaluateMatch(
            @RequestBody SkillMatchRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            SkillMatchResponseDto response = skillMatchingService.evaluateMatch(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Skill match evaluated successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid skill match request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_SKILL_MATCH_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized skill match access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "SKILL_MATCH_ACCESS_DENIED"));
        }
    }

    /**
     * Evaluates batch candidate skill matching against a target job requisition, returned ranked by composite score.
     */
    @PostMapping("/batch")
    public ResponseEntity<ApiResponse<BatchSkillMatchResponseDto>> evaluateBatch(
            @RequestBody BatchSkillMatchRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            BatchSkillMatchResponseDto response = skillMatchingService.evaluateBatch(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Batch skill matching evaluated successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid batch skill match request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_BATCH_MATCH_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized batch skill match access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "SKILL_MATCH_ACCESS_DENIED"));
        }
    }

    /**
     * Retrieves the canonical skill taxonomy and synonym registry.
     */
    @GetMapping("/synonyms")
    public ResponseEntity<ApiResponse<List<SkillSynonymEntryDto>>> getSynonyms() {
        List<SkillSynonymEntryDto> synonyms = skillMatchingService.getSynonymRegistry();
        return ResponseEntity.ok(ApiResponse.success("Skill taxonomy synonyms retrieved successfully", synonyms));
    }
}
