package com.hyrrapp.modules.support.ticket.lifecycle.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.lifecycle.dto.*;
import com.hyrrapp.modules.support.ticket.lifecycle.service.TicketLifecycleService;
import com.hyrrapp.modules.support.ticket.security.TicketActorResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/lifecycle")
@RequiredArgsConstructor
public class TicketLifecycleController {

    private final TicketLifecycleService lifecycleService;
    private final UserRepository userRepository;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<LifecycleSummaryDto> getSummary() {
        return ResponseEntity.ok(lifecycleService.getSummary());
    }

    @GetMapping("/statuses")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<StatusDefinitionDto>> getStatusDefinitions() {
        return ResponseEntity.ok(lifecycleService.getStatusDefinitions());
    }

    @GetMapping("/statuses/{code}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<StatusDefinitionDto> getStatusDefinition(@PathVariable String code) {
        StatusDefinitionDto def = lifecycleService.getStatusDefinition(code);
        if (def == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(def);
    }

    @PostMapping("/statuses")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<StatusDefinitionDto> createStatusDefinition(
            @Valid @RequestBody CreateStatusDefinitionRequest request,
            Authentication authentication) {
        User actor = TicketActorResolver.requireUser(authentication, userRepository);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lifecycleService.createStatusDefinition(request, actor.getId(), actor.getEmail()));
    }

    @GetMapping("/transitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<AllowedTransitionDto>> getAllowedTransitions() {
        return ResponseEntity.ok(lifecycleService.getAllowedTransitions());
    }

    @PostMapping("/transitions")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AllowedTransitionDto> createAllowedTransition(
            @Valid @RequestBody CreateAllowedTransitionRequest request,
            Authentication authentication) {
        User actor = TicketActorResolver.requireUser(authentication, userRepository);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(lifecycleService.createAllowedTransition(request, actor.getId(), actor.getEmail()));
    }

    @GetMapping("/configuration-audits")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Page<TicketLifecycleConfigurationAuditDto>> getConfigurationAudit(
            @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(lifecycleService.getConfigurationAudit(pageable));
    }

    @GetMapping("/tickets/{reference}/available-transitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<AvailableTransitionsResponse> getAvailableTransitions(
            @PathVariable String reference,
            Authentication authentication) {

        User user = TicketActorResolver.requireUser(authentication, userRepository);
        String callerEmail = user.getEmail();
        Long callerUserId = user.getId();
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);

        return ResponseEntity.ok(lifecycleService.getAvailableTransitions(reference, callerUserId, callerEmail, isSupportAgent));
    }

    @PostMapping("/tickets/{reference}/transitions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TicketTransitionResultDto> transitionTicket(
            @PathVariable String reference,
            @Valid @RequestBody TicketTransitionRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        User user = TicketActorResolver.requireUser(authentication, userRepository);
        String callerEmail = user.getEmail();
        Long callerUserId = user.getId();
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);
        String clientIp = resolveClientIp(servletRequest);

        TicketTransitionResultDto result = lifecycleService.transitionTicket(
                reference, request, callerUserId, callerEmail, isSupportAgent, clientIp);
        return ResponseEntity.ok(result);
    }

    private boolean isSupportAgentOrAdmin(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        for (GrantedAuthority auth : authentication.getAuthorities()) {
            String role = auth.getAuthority();
            if ("ROLE_ADMIN".equalsIgnoreCase(role) || "ROLE_SUPER_ADMIN".equalsIgnoreCase(role)
                    || "ROLE_SUPPORT_AGENT".equalsIgnoreCase(role) || "ROLE_SUPPORT_LEAD".equalsIgnoreCase(role)
                    || "ROLE_SUPPORT_TEAM_LEAD".equalsIgnoreCase(role) || role.startsWith("ROLE_SUPPORT_") || role.startsWith("SUPPORT_")
                    || role.endsWith("_SPECIALIST") || "ROLE_CUSTOMER_SUCCESS_MANAGER".equalsIgnoreCase(role)) {
                return true;
            }
        }
        return false;
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return (ip != null) ? ip : "127.0.0.1";
    }
}

