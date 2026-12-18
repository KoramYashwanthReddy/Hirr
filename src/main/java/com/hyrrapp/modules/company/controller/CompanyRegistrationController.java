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

import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/company/register")
@RequiredArgsConstructor
public class CompanyRegistrationController {

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.common.security.CompromisedPasswordChecker compromisedPasswordChecker;

    private final CompanyRegistrationService registrationService;
    private final DuplicateCompanyDetectorService duplicateDetectorService;
    private final com.hyrrapp.modules.company.service.CompanyRegistrationOtpService registrationOtpService;
    private final com.hyrrapp.modules.company.service.IdempotencyService idempotencyService;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    private final com.hyrrapp.modules.auth.repository.UserRepository userRepository;
    private final com.hyrrapp.modules.auth.service.RefreshTokenService refreshTokenService;
    private final com.hyrrapp.modules.auth.security.JwtTokenProvider tokenProvider;

    @PostMapping({"/send-otp", "/email/send-otp"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpSendResponse>> sendOtp(
            @Valid @RequestBody com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpSendRequest request) {
        if (com.hyrrapp.common.security.DisposableEmailDomainPolicy.isDisposable(request.getEmail())) {
            throw new com.hyrrapp.common.exception.BadRequestException("Use a non-temporary email address.");
        }
        com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpSendResponse response = registrationOtpService.sendOtp(request.getEmail());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping({"/verify-otp", "/email/verify-otp"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpVerifyResponse>> verifyOtp(
            @Valid @RequestBody com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpVerifyRequest request) {
        com.hyrrapp.modules.company.dto.CompanyRegistrationEmailOtpVerifyResponse response = registrationOtpService.verifyOtp(request.getEmail(), request.getOtpCode());
        return ResponseEntity.ok(ApiResponse.success(response.getMessage(), response));
    }

    @PostMapping({"/change-email", "/email/change-email"})
    public ResponseEntity<ApiResponse<Void>> changeEmail(
            @RequestParam(required = false) String sessionToken) {
        registrationOtpService.invalidateSession(sessionToken);
        return ResponseEntity.ok(ApiResponse.success("Pre-registration verification session cancelled. Please verify another email address.", null));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<CompanyRegistrationResponse>> registerCompany(
            @Valid @RequestBody CompanyRegistrationRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            HttpServletRequest servletRequest) {

        registrationOtpService.validateVerifiedSessionOrThrow(request.getVerificationSessionToken(), request.getWorkEmail());
        preflightPassword(request.getPassword());

        String actorEmail = request.getWorkEmail();
        String opType = "COMPANY_REGISTRATION";

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            java.util.Optional<com.hyrrapp.modules.company.service.IdempotencyService.IdempotencyExecutionResult> cached =
                    idempotencyService.startOrCheckOperation(idempotencyKey, opType, actorEmail, request);
            if (cached.isPresent()) {
                try {
                    CompanyRegistrationResponse cachedRes = objectMapper.readValue(
                            cached.get().getResponsePayload(), CompanyRegistrationResponse.class);
                    issueRefreshCredential(cachedRes, servletRequest);
                    return ResponseEntity.status(HttpStatus.CREATED)
                            .body(ApiResponse.success("Company registration retrieved (idempotent replay)", cachedRes));
                } catch (Exception ignored) {}
            }
        }

        try {
            CompanyRegistrationResponse response = registrationService.registerCompany(request);
            issueRefreshCredential(response, servletRequest);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.completeOperation(idempotencyKey, opType, actorEmail, response, 201,
                        response.getCompanyId() != null ? String.valueOf(response.getCompanyId()) : null);
            }

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success("Company registration submitted successfully", response));
        } catch (Exception ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.failOperation(idempotencyKey, opType, actorEmail, ex.getMessage());
            }
            throw ex;
        }
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CompanyRegistrationResponse>> registerCompanyMultipart(
            @ModelAttribute CompanyRegistrationRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestParam(value = "files", required = false) MultipartFile[] files,
            @RequestParam(value = "docTypes", required = false) String[] docTypes,
            @RequestParam(value = "incorporationDoc", required = false) MultipartFile incorporationDoc,
            @RequestParam(value = "taxDoc", required = false) MultipartFile taxDoc,
            @RequestParam(value = "addressDoc", required = false) MultipartFile addressDoc,
            @RequestParam(value = "logoDoc", required = false) MultipartFile logoDoc,
            HttpServletRequest servletRequest) {

        registrationOtpService.validateVerifiedSessionOrThrow(request.getVerificationSessionToken(), request.getWorkEmail());
        preflightPassword(request.getPassword());

        String actorEmail = request.getWorkEmail();
        String opType = "COMPANY_REGISTRATION";

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            java.util.Optional<com.hyrrapp.modules.company.service.IdempotencyService.IdempotencyExecutionResult> cached =
                    idempotencyService.startOrCheckOperation(idempotencyKey, opType, actorEmail, request);
            if (cached.isPresent()) {
                try {
                    CompanyRegistrationResponse cachedRes = objectMapper.readValue(
                            cached.get().getResponsePayload(), CompanyRegistrationResponse.class);
                    issueRefreshCredential(cachedRes, servletRequest);
                    return ResponseEntity.status(HttpStatus.CREATED)
                            .body(ApiResponse.success("Company registration retrieved (idempotent replay)", cachedRes));
                } catch (Exception ignored) {}
            }
        }

        List<MultipartFile> fileList = new ArrayList<>();
        List<String> docTypeList = new ArrayList<>();

        if (files != null && files.length > 0) {
            for (int i = 0; i < files.length; i++) {
                if (files[i] != null && !files[i].isEmpty()) {
                    fileList.add(files[i]);
                    docTypeList.add(docTypes != null && i < docTypes.length && docTypes[i] != null && !docTypes[i].isBlank()
                            ? docTypes[i] : "VERIFICATION_DOCUMENT");
                }
            }
        }

        if (incorporationDoc != null && !incorporationDoc.isEmpty() && !fileList.contains(incorporationDoc)) {
            fileList.add(incorporationDoc);
            docTypeList.add("incorporationDoc");
        }
        if (taxDoc != null && !taxDoc.isEmpty() && !fileList.contains(taxDoc)) {
            fileList.add(taxDoc);
            docTypeList.add("taxDoc");
        }
        if (addressDoc != null && !addressDoc.isEmpty() && !fileList.contains(addressDoc)) {
            fileList.add(addressDoc);
            docTypeList.add("addressDoc");
        }
        if (logoDoc != null && !logoDoc.isEmpty() && !fileList.contains(logoDoc)) {
            fileList.add(logoDoc);
            docTypeList.add("logoDoc");
        }

        try {
            CompanyRegistrationResponse response = registrationService.registerCompany(
                    request,
                    fileList.toArray(new MultipartFile[0]),
                    docTypeList.toArray(new String[0])
            );
            issueRefreshCredential(response, servletRequest);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.completeOperation(idempotencyKey, opType, actorEmail, response, 201,
                        response.getCompanyId() != null ? String.valueOf(response.getCompanyId()) : null);
            }

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success("Company registration submitted successfully", response));
        } catch (Exception ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.failOperation(idempotencyKey, opType, actorEmail, ex.getMessage());
            }
            throw ex;
        }
    }

    private void preflightPassword(String password) {
        if (!com.hyrrapp.common.validation.StrongPasswordValidator.isAcceptable(password)) {
            throw new com.hyrrapp.common.exception.BadRequestException(
                    "Password must be between 15 and 256 characters and must not be commonly used.");
        }
        if (compromisedPasswordChecker == null) return;
        try {
            if (compromisedPasswordChecker.isCompromised(password)) {
                throw new com.hyrrapp.common.exception.BadRequestException(
                        "Choose a password that has not appeared in known breach data.");
            }
        } catch (IllegalStateException unavailable) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "Password screening is temporarily unavailable.");
        }
    }

    private void issueRefreshCredential(CompanyRegistrationResponse response, HttpServletRequest request) {
        var owner = userRepository.findByEmail(response.getOwnerEmail())
                .orElseThrow(() -> new IllegalStateException("Company registration owner was not persisted"));
        var refreshCredential = refreshTokenService.createRefreshToken(owner, request);
        var principal = com.hyrrapp.modules.auth.security.UserPrincipal.create(owner);
        response.setToken(tokenProvider.generateTokenFromUserDetails(principal, refreshCredential.getSessionId()));
        response.setRefreshToken(refreshCredential.getRawToken());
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
