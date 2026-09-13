package com.hyrrapp.modules.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.criteria.ApplicationSearchCriteria;
import com.hyrrapp.modules.search.service.ApplicationSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications/search")
@RequiredArgsConstructor
public class ApplicationSearchController {

    private final ApplicationSearchService applicationSearchService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationResponse>>> searchApplications(
            @ModelAttribute ApplicationSearchCriteria criteria,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        PageResponse<JobApplicationResponse> response = applicationSearchService.searchApplications(criteria, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Applications search results retrieved successfully", response));
    }
}
