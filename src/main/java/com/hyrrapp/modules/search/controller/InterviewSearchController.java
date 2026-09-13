package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.search.criteria.InterviewSearchCriteria;
import com.hyrrapp.modules.search.service.InterviewSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/interviews/search")
@RequiredArgsConstructor
public class InterviewSearchController {

    private final InterviewSearchService interviewSearchService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<InterviewResponse>>> searchInterviews(
            @ModelAttribute InterviewSearchCriteria criteria,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        PageResponse<InterviewResponse> response = interviewSearchService.searchInterviews(criteria, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Interviews search results retrieved successfully", response));
    }
}
