package com.hyrrapp.modules.support.customer.feedback.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.customer.feedback.dto.*;
import com.hyrrapp.modules.support.customer.feedback.service.CustomerSupportFeedbackService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.hyrrapp.modules.support.ticket.security.TicketActorResolver;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class CustomerSupportFeedbackController {

    private final CustomerSupportFeedbackService feedbackService;
    private final UserRepository userRepository;
    private final SupportAuthorizationService supportAuthorizationService;

    // --- PREFERENCES ENDPOINTS ---

    @GetMapping("/api/v1/support/preferences")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CustomerSupportPreferencesDto> getPreferences(Authentication authentication) {
        Long userId = TicketActorResolver.requireUser(authentication, userRepository).getId();

        CustomerSupportPreferencesDto preferences = feedbackService.getPreferences(userId);
        return ResponseEntity.ok(preferences);
    }

    @PutMapping("/api/v1/support/preferences")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CustomerSupportPreferencesDto> updatePreferences(
            @Valid @RequestBody UpdateCustomerSupportPreferencesRequest request,
            Authentication authentication) {
        Long userId = TicketActorResolver.requireUser(authentication, userRepository).getId();

        CustomerSupportPreferencesDto updated = feedbackService.updatePreferences(userId, request);
        return ResponseEntity.ok(updated);
    }

    // --- FEEDBACK & SATISFACTION ENDPOINTS ---

    @GetMapping("/api/v1/support/tickets/{reference}/feedback/eligibility")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SupportFeedbackEligibilityDto> checkEligibility(
            @PathVariable("reference") String reference,
            Authentication authentication) {
        User user = TicketActorResolver.requireUser(authentication, userRepository);
        String email = user.getEmail();
        Long userId = user.getId();
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);

        SupportFeedbackEligibilityDto eligibility = feedbackService.checkFeedbackEligibility(reference, userId, email, isSupportAgent);
        return ResponseEntity.ok(eligibility);
    }

    @PostMapping("/api/v1/support/tickets/{reference}/feedback")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SupportFeedbackRecordDto> submitFeedback(
            @PathVariable("reference") String reference,
            @Valid @RequestBody SubmitSupportFeedbackRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        User user = TicketActorResolver.requireUser(authentication, userRepository);
        String email = user.getEmail();
        Long userId = user.getId();
        String name = user.getName() != null ? user.getName() : email.split("@")[0];
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";

        SupportFeedbackRecordDto record = feedbackService.submitFeedback(
                reference, request, userId, email, name, isSupportAgent, clientIp);
        return ResponseEntity.status(HttpStatus.CREATED).body(record);
    }

    @GetMapping("/api/v1/support/tickets/{reference}/feedback")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SupportFeedbackRecordDto> getFeedback(
            @PathVariable("reference") String reference,
            Authentication authentication) {
        User user = TicketActorResolver.requireUser(authentication, userRepository);
        String email = user.getEmail();
        Long userId = user.getId();
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);

        SupportFeedbackRecordDto record = feedbackService.getFeedbackForTicket(reference, userId, email, isSupportAgent);
        if (record == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(record);
    }

    private boolean isUserSupportAgent(Long userId, Authentication authentication) {
        if (authentication != null && authentication.getAuthorities() != null) {
            boolean hasRole = authentication.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equalsIgnoreCase("ROLE_SUPPORT_AGENT")
                            || a.getAuthority().equalsIgnoreCase("ROLE_ADMIN")
                            || a.getAuthority().equalsIgnoreCase("ROLE_SUPER_ADMIN"));
            if (hasRole) return true;
        }
        return supportAuthorizationService != null && supportAuthorizationService.hasPermission(userId, "PERM-SUPPORT-READ");
    }
}

