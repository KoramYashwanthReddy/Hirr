package com.hyrrapp.modules.support.ticket.lifecycle.mutation.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.TicketLifecycleMutationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/tickets/{reference}")
@RequiredArgsConstructor
public class TicketLifecycleMutationController {

    private final TicketLifecycleMutationService mutationService;
    private final UserRepository userRepository;
    private final SupportAuthorizationService supportAuthorizationService;

    @GetMapping("/lifecycle-options")
    public ResponseEntity<CustomerLifecycleOptionsDto> getLifecycleOptions(
            @PathVariable("reference") String reference,
            Authentication authentication) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);

        CustomerLifecycleOptionsDto options = mutationService.getLifecycleOptions(reference, userId, isSupportAgent);
        return ResponseEntity.ok(options);
    }

    @PostMapping("/reopen")
    public ResponseEntity<TicketDto> reopenTicket(
            @PathVariable("reference") String reference,
            @Valid @RequestBody TicketReopenRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        String name = user != null && user.getName() != null ? user.getName() : email.split("@")[0];
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";

        TicketDto result = mutationService.reopenTicket(reference, request, userId, email, name, isSupportAgent, clientIp);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/cancel")
    public ResponseEntity<TicketDto> cancelTicket(
            @PathVariable("reference") String reference,
            @Valid @RequestBody TicketCancelRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        String name = user != null && user.getName() != null ? user.getName() : email.split("@")[0];
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";

        TicketDto result = mutationService.cancelTicket(reference, request, userId, email, name, isSupportAgent, clientIp);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/follow-ups")
    public ResponseEntity<TicketFollowUpRecordDto> submitFollowUp(
            @PathVariable("reference") String reference,
            @Valid @RequestBody TicketFollowUpRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        String name = user != null && user.getName() != null ? user.getName() : email.split("@")[0];
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";

        TicketFollowUpRecordDto result = mutationService.submitFollowUp(reference, request, userId, email, name, isSupportAgent, clientIp);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/follow-ups")
    public ResponseEntity<List<TicketFollowUpRecordDto>> getFollowUps(
            @PathVariable("reference") String reference,
            Authentication authentication) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);

        List<TicketFollowUpRecordDto> list = mutationService.getFollowUps(reference, userId, isSupportAgent);
        return ResponseEntity.ok(list);
    }

    @PostMapping("/resolution-confirmations")
    public ResponseEntity<ResolutionConfirmationRecordDto> confirmResolution(
            @PathVariable("reference") String reference,
            @Valid @RequestBody ResolutionConfirmationRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        String name = user != null && user.getName() != null ? user.getName() : email.split("@")[0];
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";

        ResolutionConfirmationRecordDto result = mutationService.confirmResolution(reference, request, userId, email, name, isSupportAgent, clientIp);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/resolution-confirmations")
    public ResponseEntity<List<ResolutionConfirmationRecordDto>> getResolutionConfirmations(
            @PathVariable("reference") String reference,
            Authentication authentication) {
        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isUserSupportAgent(userId, authentication);

        List<ResolutionConfirmationRecordDto> list = mutationService.getResolutionConfirmations(reference, userId, isSupportAgent);
        return ResponseEntity.ok(list);
    }

    private String resolveEmail(Authentication authentication) {
        if (authentication == null) return "candidate@hirrapp.com";
        return authentication.getName();
    }

    private User resolveUser(String email) {
        if (email == null || userRepository == null) return null;
        try {
            return userRepository.findByEmail(email).orElse(null);
        } catch (Exception ex) {
            log.debug("Error looking up user by email {}: {}", email, ex.getMessage());
            return null;
        }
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
