package com.hyrrapp.modules.support.ticket.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.dto.*;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/tickets")
@RequiredArgsConstructor
public class SupportTicketController {

    private final SupportTicketService ticketService;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator supportSecurity;

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.hasPermission('support.dashboard.read')")
    public ResponseEntity<TicketSummaryDto> getSummary() {
        return ResponseEntity.ok(ticketService.getSummary());
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TicketDto> createTicket(
            @Valid @RequestBody CreateTicketRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String requesterEmail = resolveEmail(authentication);
        User user = resolveUser(requesterEmail);
        Long requesterUserId = user != null ? user.getId() : 2L;
        String requesterName = user != null && user.getName() != null ? user.getName() : requesterEmail.split("@")[0];
        String clientIp = resolveClientIp(servletRequest);

        TicketDto created = ticketService.createTicket(request, requesterUserId, requesterEmail, requesterName, clientIp);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{reference}")
    @PreAuthorize("@supportSecurity.canAccessTicket(#reference)")
    public ResponseEntity<TicketDto> getTicketByReference(
            @PathVariable String reference,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);
        String clientIp = resolveClientIp(servletRequest);

        TicketDto ticket = ticketService.getTicketByReference(reference, callerUserId, callerEmail, isSupportAgent, clientIp);
        return ResponseEntity.ok(ticket);
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TicketPageResponse<TicketDto>> getRequesterTickets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status,
            Authentication authentication) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;

        TicketPageResponse<TicketDto> response = ticketService.getRequesterTickets(callerUserId, page, size, status);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/agent")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ESCALATION_MANAGER', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TicketPageResponse<TicketDto>> getAgentTickets(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false, defaultValue = "GLOBAL") String agentScope,
            Authentication authentication) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;

        // Secure Scope Enforcement: Do not trust client-supplied scope parameters over authenticated assignment
        if (authentication != null && authentication.getPrincipal() instanceof com.hyrrapp.modules.auth.security.UserPrincipal principal) {
            String assignedScope = supportSecurity.resolveUserCompanyScope(principal.getId());
            if (assignedScope != null && !"GLOBAL".equalsIgnoreCase(assignedScope)) {
                agentScope = assignedScope;
                companyId = assignedScope;
            }
        }

        TicketPageResponse<TicketDto> response = ticketService.getAgentTickets(callerUserId, agentScope, page, size, status, companyId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{reference}/classification")
    @PreAuthorize("@supportSecurity.canModifyTicket(#reference)")
    public ResponseEntity<TicketDto> updateTicketClassification(
            @PathVariable String reference,
            @Valid @RequestBody com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 1L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);
        String clientIp = resolveClientIp(servletRequest);

        TicketDto updated = ticketService.updateTicketClassification(reference, request, callerUserId, callerEmail, isSupportAgent, clientIp);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{reference}/transitions")
    @PreAuthorize("@supportSecurity.canModifyTicket(#reference)")
    public ResponseEntity<com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto> transitionTicketStatus(
            @PathVariable String reference,
            @Valid @RequestBody com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);
        String clientIp = resolveClientIp(servletRequest);

        com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionResultDto result =
                ticketService.transitionTicketStatus(reference, request, callerUserId, callerEmail, isSupportAgent, clientIp);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{reference}/available-transitions")
    @PreAuthorize("@supportSecurity.canAccessTicket(#reference)")
    public ResponseEntity<com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse> getAvailableTransitions(
            @PathVariable String reference,
            Authentication authentication) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);

        com.hyrrapp.modules.support.ticket.lifecycle.dto.AvailableTransitionsResponse response =
                ticketService.getAvailableTransitions(reference, callerUserId, isSupportAgent);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/audits")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<List<TicketAuditLogDto>> getAudits(
            @RequestParam(required = false) String reference,
            @RequestParam(required = false) Long actorUserId) {

        return ResponseEntity.ok(ticketService.getAudits(reference, actorUserId));
    }

    private String resolveEmail(Authentication authentication) {
        if (authentication != null && authentication.getName() != null) {
            return authentication.getName();
        }
        return "admin.support@hyrrapp.com";
    }

    private User resolveUser(String email) {
        if (userRepository != null && email != null) {
            return userRepository.findByEmail(email).orElse(null);
        }
        return null;
    }

    private boolean isSupportAgentOrAdmin(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) {
            return false;
        }
        for (GrantedAuthority ga : authentication.getAuthorities()) {
            String auth = ga.getAuthority();
            if ("ROLE_ADMIN".equals(auth) || "ROLE_SUPER_ADMIN".equals(auth) || auth.startsWith("ROLE_SUPPORT_")) {
                return true;
            }
        }
        return false;
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String xForwarded = request.getHeader("X-Forwarded-For");
        if (xForwarded != null && !xForwarded.isBlank()) {
            return xForwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}
