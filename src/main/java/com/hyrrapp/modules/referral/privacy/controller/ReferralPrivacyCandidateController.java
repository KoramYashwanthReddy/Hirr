package com.hyrrapp.modules.referral.privacy.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.referral.privacy.dto.*;
import com.hyrrapp.modules.referral.privacy.service.ReferralPrivacyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Candidate Self-Service Privacy & Data Erasure REST Controller (Module 95).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals/privacy")
@RequiredArgsConstructor
public class ReferralPrivacyCandidateController {

    private final ReferralPrivacyService privacyService;
    private final UserRepository userRepository;

    @PostMapping("/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ReferralPrivacyRequestDto>> submitPrivacyRequest(
            @Valid @RequestBody SubmitReferralPrivacyRequest request,
            Authentication authentication
    ) {
        log.info("Candidate submitting referral privacy request: type={}, companyId={}",
                request.getRequestType(), request.getCompanyId());
        ReferralPrivacyRequestDto result = privacyService.submitPrivacyRequest(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Privacy request submitted successfully", result));
    }

    @GetMapping("/requests")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<ReferralPrivacyRequestDto>>> getMyPrivacyRequests(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication
    ) {
        User candidate = resolveUser(authentication);
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, 50);
        Pageable pageable = PageRequest.of(boundedPage, boundedSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<ReferralPrivacyRequestDto> requests = privacyService.getCandidatePrivacyRequests(
                candidate.getId(), authentication, pageable);
        return ResponseEntity.ok(ApiResponse.success("Privacy requests retrieved successfully", PageResponse.of(requests)));
    }

    @GetMapping("/classification-catalog")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralDataClassificationDto>>> getClassificationCatalog() {
        List<ReferralDataClassificationDto> catalog = privacyService.getClassificationCatalog();
        return ResponseEntity.ok(ApiResponse.success("Privacy data classification inventory retrieved", catalog));
    }

    private User resolveUser(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            throw new AccessDeniedException("Unauthenticated request");
        }
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found"));
    }
}

