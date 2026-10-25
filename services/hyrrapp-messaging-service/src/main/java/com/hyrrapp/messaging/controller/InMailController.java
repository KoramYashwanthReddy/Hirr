package com.hyrrapp.messaging.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.messaging.dto.InMailQuotaResponse;
import com.hyrrapp.messaging.dto.InMailResponse;
import com.hyrrapp.messaging.dto.RespondInMailRequest;
import com.hyrrapp.messaging.dto.SendInMailRequest;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.InMailService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping({"/api/v1/inmail", "/api/inmail"})
@RequiredArgsConstructor
public class InMailController {

    private final InMailService inMailService;

    @PostMapping("/send")
    public ResponseEntity<ApiResponse<InMailResponse>> sendInMail(
            @AuthenticationPrincipal MessagingPrincipal principal,
            @Valid @RequestBody SendInMailRequest request
    ) {
        validateAuth(principal);
        InMailResponse response = inMailService.sendInMail(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("InMail sent successfully", response));
    }

    @PostMapping("/{id}/respond")
    public ResponseEntity<ApiResponse<InMailResponse>> respondToInMail(
            @PathVariable Long id,
            @AuthenticationPrincipal MessagingPrincipal principal,
            @Valid @RequestBody RespondInMailRequest request
    ) {
        validateAuth(principal);
        InMailResponse response = inMailService.respondToInMail(id, principal, request);
        return ResponseEntity.ok(ApiResponse.success("InMail response recorded successfully", response));
    }

    @GetMapping("/quota")
    public ResponseEntity<ApiResponse<InMailQuotaResponse>> getQuota(
            @AuthenticationPrincipal MessagingPrincipal principal,
            @RequestParam(required = false) Long companyId
    ) {
        validateAuth(principal);
        Long effectiveCompanyId = companyId != null ? companyId : principal.getCompanyId();
        InMailQuotaResponse response = inMailService.getQuota(principal.getId(), effectiveCompanyId);
        return ResponseEntity.ok(ApiResponse.success("InMail quota retrieved successfully", response));
    }

    @GetMapping("/sent")
    public ResponseEntity<ApiResponse<PageResponse<InMailResponse>>> getSentInMails(
            @AuthenticationPrincipal MessagingPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        validateAuth(principal);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50));
        PageResponse<InMailResponse> response = inMailService.getSentInMails(principal.getId(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Sent InMails retrieved successfully", response));
    }

    @GetMapping("/received")
    public ResponseEntity<ApiResponse<PageResponse<InMailResponse>>> getReceivedInMails(
            @AuthenticationPrincipal MessagingPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        validateAuth(principal);
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 50));
        PageResponse<InMailResponse> response = inMailService.getReceivedInMails(principal.getId(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Received InMails retrieved successfully", response));
    }

    private void validateAuth(MessagingPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new UnauthorizedException("Authentication is required to perform InMail operations");
        }
    }
}
