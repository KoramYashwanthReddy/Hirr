package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.company.dto.CompanyRegistrationRequest;
import com.hyrrapp.modules.company.dto.CompanyRegistrationResponse;
import com.hyrrapp.modules.company.service.CompanyRegistrationService;
import com.hyrrapp.modules.company.service.DuplicateCompanyDetectorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/company/register")
@RequiredArgsConstructor
public class CompanyRegistrationController {

    private final CompanyRegistrationService registrationService;
    private final DuplicateCompanyDetectorService duplicateDetectorService;

    @PostMapping
    public ResponseEntity<ApiResponse<CompanyRegistrationResponse>> registerCompany(
            @Valid @RequestBody CompanyRegistrationRequest request) {
        CompanyRegistrationResponse response = registrationService.registerCompany(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Company registration submitted successfully", response));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@RequestParam String token) {
        registrationService.verifyEmailToken(token);
        return ResponseEntity.ok(ApiResponse.success("Work email verified successfully", null));
    }

    @GetMapping("/check-domain")
    public ResponseEntity<ApiResponse<Map<String, Object>>> checkDomainMatch(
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
        return ResponseEntity.ok(ApiResponse.success("Domain match evaluated", result));
    }
}
