package com.hyrrapp.modules.email.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/emails")
@RequiredArgsConstructor
public class EmailController {

    private final EmailCommunicationService emailCommunicationService;

    private static final int MAX_PAGE_SIZE = 50;

    private Pageable createPageable(int page, int size, String sortDirection) {
        int boundedPage = Math.max(0, page);
        int boundedSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(boundedPage, boundedSize, Sort.by(direction, "createdAt"));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<EmailResponse>>> getEmails(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Pageable pageable = createPageable(page, size, sortDirection);
        PageResponse<EmailResponse> response = emailCommunicationService.getEmails(userDetails.getUsername(), pageable);
        return ResponseEntity.ok(ApiResponse.success("Email history retrieved successfully", response));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<PageResponse<EmailResponse>>> getEmailsByStatus(
            @PathVariable EmailStatus status,
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "desc") String sortDirection
    ) {
        Pageable pageable = createPageable(page, size, sortDirection);
        PageResponse<EmailResponse> response = emailCommunicationService.getEmailsByStatus(userDetails.getUsername(), status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Email history retrieved successfully", response));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmailResponse>> getEmailById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        EmailResponse response = emailCommunicationService.getEmailById(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Email details retrieved successfully", response));
    }

    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiResponse<EmailResponse>> retryEmail(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        EmailResponse response = emailCommunicationService.retryFailedEmail(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Email retry processed", response));
    }
}
