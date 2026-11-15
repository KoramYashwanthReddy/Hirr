package com.hyrrapp.modules.support.agent.workspace.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxCountsDto;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxSearchCriteria;
import com.hyrrapp.modules.support.agent.workspace.dto.AgentInboxTicketDto;
import com.hyrrapp.modules.support.agent.workspace.service.AgentWorkspaceService;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/agent")
@RequiredArgsConstructor
public class AgentWorkspaceController {

    private final AgentWorkspaceService agentWorkspaceService;
    private final UserRepository userRepository;
    private final SupportAuthorizationService supportAuthorizationService;

    @GetMapping("/inbox")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'ESCALATION_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TicketPageResponse<AgentInboxTicketDto>> getAgentInbox(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dateTo,
            @RequestParam(required = false, defaultValue = "updatedAt") String sortField,
            @RequestParam(required = false, defaultValue = "DESC") String sortDirection,
            @RequestParam(required = false, defaultValue = "0") Integer page,
            @RequestParam(required = false, defaultValue = "10") Integer size,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 1L;

        if (!isAuthorizedAgentOrAdmin(userId, authentication)) {
            throw new AccessDeniedException("Access denied: Support agent or administrative credentials required for agent inbox");
        }

        boolean isGlobalAdmin = isGlobalAdmin(authentication);
        String agentCompanyScope = resolveAgentScope(user, isGlobalAdmin);

        AgentInboxSearchCriteria criteria = AgentInboxSearchCriteria.builder()
                .query(query)
                .status(status)
                .priority(priority)
                .severity(severity)
                .category(category)
                .companyId(companyId)
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .sortField(sortField)
                .sortDirection(sortDirection)
                .page(page)
                .size(size)
                .build();

        TicketPageResponse<AgentInboxTicketDto> response =
                agentWorkspaceService.searchAgentInbox(userId, agentCompanyScope, criteria, isGlobalAdmin);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/inbox/counts")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'ESCALATION_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentInboxCountsDto> getInboxCounts(
            @RequestParam(required = false) String companyId,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 1L;

        if (!isAuthorizedAgentOrAdmin(userId, authentication)) {
            throw new AccessDeniedException("Access denied: Support agent or administrative credentials required for inbox counts");
        }

        boolean isGlobalAdmin = isGlobalAdmin(authentication);
        String agentCompanyScope = resolveAgentScope(user, isGlobalAdmin);

        AgentInboxCountsDto counts =
                agentWorkspaceService.getInboxCounts(userId, agentCompanyScope, companyId, isGlobalAdmin);

        return ResponseEntity.ok(counts);
    }

    @GetMapping("/tickets/{reference}")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'ESCALATION_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentInboxTicketDto> getTicketDetail(
            @PathVariable("reference") String reference,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 1L;

        if (!isAuthorizedAgentOrAdmin(userId, authentication)) {
            throw new AccessDeniedException("Access denied: Support agent or administrative credentials required for agent ticket detail");
        }

        boolean isGlobalAdmin = isGlobalAdmin(authentication);
        String agentCompanyScope = resolveAgentScope(user, isGlobalAdmin);
        String clientIp = servletRequest != null ? servletRequest.getRemoteAddr() : "127.0.0.1";

        AgentInboxTicketDto detail =
                agentWorkspaceService.getTicketDetail(reference, userId, agentCompanyScope, isGlobalAdmin, clientIp);

        return ResponseEntity.ok(detail);
    }

    @GetMapping("/tickets/{reference}/history")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'SUPPORT_QUALITY_AUDITOR', 'SUPPORT_AUDITOR', 'ESCALATION_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<TicketHistoryRecordDto>> getTicketHistory(
            @PathVariable("reference") String reference,
            Authentication authentication) {

        String email = resolveEmail(authentication);
        User user = resolveUser(email);
        Long userId = user != null ? user.getId() : 1L;

        if (!isAuthorizedAgentOrAdmin(userId, authentication)) {
            throw new AccessDeniedException("Access denied: Support agent or administrative credentials required for agent ticket history");
        }

        boolean isGlobalAdmin = isGlobalAdmin(authentication);
        String agentCompanyScope = resolveAgentScope(user, isGlobalAdmin);

        List<TicketHistoryRecordDto> history =
                agentWorkspaceService.getTicketHistory(reference, userId, agentCompanyScope, isGlobalAdmin);

        return ResponseEntity.ok(history);
    }

    private String resolveEmail(Authentication authentication) {
        if (authentication == null) return "agent.triage@hyrrapp.com";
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

    private boolean isAuthorizedAgentOrAdmin(Long userId, Authentication authentication) {
        if (authentication != null && authentication.getAuthorities() != null) {
            for (GrantedAuthority ga : authentication.getAuthorities()) {
                String auth = ga.getAuthority();
                if (auth.equalsIgnoreCase("ROLE_SUPPORT_AGENT")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_SPECIALIST")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_LEAD")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_TEAM_LEAD")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_MANAGER")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_ADMIN")
                        || auth.equalsIgnoreCase("ROLE_TECHNICAL_SUPPORT_SPECIALIST")
                        || auth.equalsIgnoreCase("ROLE_BILLING_SUPPORT_SPECIALIST")
                        || auth.equalsIgnoreCase("ROLE_TRUST_SAFETY_SPECIALIST")
                        || auth.equalsIgnoreCase("ROLE_CUSTOMER_SUCCESS_MANAGER")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_QUALITY_AUDITOR")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_AUDITOR")
                        || auth.equalsIgnoreCase("ROLE_ESCALATION_MANAGER")
                        || auth.equalsIgnoreCase("ROLE_ADMIN")
                        || auth.equalsIgnoreCase("ROLE_SUPER_ADMIN")) {
                    return true;
                }
            }
        }
        return supportAuthorizationService != null &&
                (supportAuthorizationService.hasPermission(userId, "support.ticket.read")
                        || supportAuthorizationService.hasPermission(userId, "PERM-SUPPORT-READ")
                        || supportAuthorizationService.hasPermission(userId, "PERM-ADMIN-ACCESS"));
    }

    private boolean isGlobalAdmin(Authentication authentication) {
        if (authentication != null && authentication.getAuthorities() != null) {
            for (GrantedAuthority ga : authentication.getAuthorities()) {
                String auth = ga.getAuthority();
                if (auth.equalsIgnoreCase("ROLE_ADMIN")
                        || auth.equalsIgnoreCase("ROLE_SUPER_ADMIN")
                        || auth.equalsIgnoreCase("ROLE_SUPPORT_ADMIN")) {
                    return true;
                }
            }
        }
        return false;
    }

    private String resolveAgentScope(User user, boolean isGlobalAdmin) {
        if (isGlobalAdmin) return "GLOBAL";
        if (user != null && user.getCompanyMembers() != null && !user.getCompanyMembers().isEmpty()) {
            for (var member : user.getCompanyMembers()) {
                if (member.getCompany() != null && member.getCompany().getId() != null) {
                    return String.valueOf(member.getCompany().getId());
                }
            }
        }
        return "GLOBAL";
    }
}
