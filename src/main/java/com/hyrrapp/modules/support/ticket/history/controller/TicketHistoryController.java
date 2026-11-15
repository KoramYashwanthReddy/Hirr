package com.hyrrapp.modules.support.ticket.history.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.history.dto.CreateResolutionRecordRequest;
import com.hyrrapp.modules.support.ticket.history.dto.HistorySummaryDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketResolutionRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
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
@RequestMapping("/api/v1/support")
@RequiredArgsConstructor
public class TicketHistoryController {

    private final TicketHistoryService ticketHistoryService;
    private final UserRepository userRepository;

    @GetMapping("/history/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<HistorySummaryDto> getSummary() {
        return ResponseEntity.ok(ticketHistoryService.getSummary());
    }

    @GetMapping("/tickets/{reference}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TicketPageResponse<TicketHistoryRecordDto>> getTicketHistory(
            @PathVariable String reference,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String activityType,
            Authentication authentication) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);

        TicketPageResponse<TicketHistoryRecordDto> historyPage = ticketHistoryService.getTicketHistory(
                reference, page, size, activityType, callerUserId, callerEmail, isSupportAgent);

        return ResponseEntity.ok(historyPage);
    }

    @GetMapping("/tickets/{reference}/resolution")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<TicketResolutionRecordDto> getLatestResolution(
            @PathVariable String reference,
            Authentication authentication) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);

        return ticketHistoryService.getLatestResolution(reference, callerUserId, isSupportAgent)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/tickets/{reference}/resolutions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<TicketResolutionRecordDto>> getResolutionHistory(
            @PathVariable String reference,
            Authentication authentication) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);

        List<TicketResolutionRecordDto> resolutions = ticketHistoryService.getResolutionHistory(
                reference, callerUserId, isSupportAgent);

        return ResponseEntity.ok(resolutions);
    }

    @PostMapping("/tickets/{reference}/resolution")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SUPPORT_AGENT', 'SUPPORT_LEAD')")
    public ResponseEntity<TicketResolutionRecordDto> createOrUpdateResolution(
            @PathVariable String reference,
            @Valid @RequestBody CreateResolutionRecordRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 2L;
        String callerName = (user != null && user.getName() != null) ? user.getName() : "Support Agent";
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);
        String clientIp = resolveClientIp(servletRequest);

        TicketResolutionRecordDto created = ticketHistoryService.createOrUpdateResolution(
                reference, request, callerUserId, callerEmail, callerName, isSupportAgent, clientIp);

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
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
        for (GrantedAuthority auth : authentication.getAuthorities()) {
            String role = auth.getAuthority();
            if ("ROLE_ADMIN".equalsIgnoreCase(role) || "ROLE_SUPER_ADMIN".equalsIgnoreCase(role)
                    || "ROLE_SUPPORT_AGENT".equalsIgnoreCase(role) || "ROLE_SUPPORT_LEAD".equalsIgnoreCase(role)) {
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
