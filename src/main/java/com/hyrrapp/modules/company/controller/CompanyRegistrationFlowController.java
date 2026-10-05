package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.service.CompanyRegistrationWorkflowService;
import com.hyrrapp.modules.company.service.DuplicateCompanyDetectorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/company-registration")
@RequiredArgsConstructor
public class CompanyRegistrationFlowController {

    private final CompanyRegistrationWorkflowService registrationWorkflowService;
    private final DuplicateCompanyDetectorService duplicateDetectorService;

    @PostMapping("/submit")
    public ResponseEntity<ApiResponse<Map<String, Object>>> submitRegistration(
            @Valid @RequestBody RegistrationSubmissionRequest request) {
        Map<String, Object> response = registrationWorkflowService.submitRegistration(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Company registration submitted successfully for verification", response));
    }

    @PostMapping("/draft")
    public ResponseEntity<ApiResponse<RegistrationDraftResponse>> saveDraft(
            @RequestBody RegistrationDraftRequest request,
            Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Authentication required to save draft"));
        }
        RegistrationDraftResponse response = registrationWorkflowService.saveDraft(authentication.getName(), request);
        return ResponseEntity.ok(ApiResponse.success("Registration draft saved successfully", response));
    }

    @GetMapping("/draft")
    public ResponseEntity<ApiResponse<RegistrationDraftResponse>> getDraft(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.error("Authentication required to retrieve draft"));
        }
        RegistrationDraftResponse response = registrationWorkflowService.getDraft(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Registration draft retrieved", response));
    }

    @GetMapping("/check-domain")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkDomain(
            @RequestParam String email,
            @RequestParam String website) {
        String extractedWebsiteDomain = duplicateDetectorService.extractDomainFromUrl(website);
        String ownerDomain = email.contains("@") ? email.substring(email.indexOf('@') + 1).toLowerCase().trim() : "";
        boolean domainMatched = !ownerDomain.isBlank() && !extractedWebsiteDomain.isBlank() && ownerDomain.equalsIgnoreCase(extractedWebsiteDomain);

        Map<String, Object> result = Map.of(
                "emailDomain", ownerDomain,
                "websiteDomain", extractedWebsiteDomain,
                "domainMatched", domainMatched
        );
        return ResponseEntity.ok(ApiResponse.success("Domain check completed", result));
    }
}
