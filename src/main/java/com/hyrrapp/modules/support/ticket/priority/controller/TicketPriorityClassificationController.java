package com.hyrrapp.modules.support.ticket.priority.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.priority.dto.*;
import com.hyrrapp.modules.support.ticket.priority.service.TicketPriorityClassificationService;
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
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/priority-classification")
@RequiredArgsConstructor
public class TicketPriorityClassificationController {

    private final TicketPriorityClassificationService priorityClassificationService;
    private final SupportTicketService supportTicketService;
    private final UserRepository userRepository;

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PriorityClassificationSummaryDto> getSummary() {
        return ResponseEntity.ok(priorityClassificationService.getSummary());
    }

    @GetMapping("/options")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ClassificationOptionsDto> getOptions(Authentication authentication) {
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);
        return ResponseEntity.ok(priorityClassificationService.getOptions(isSupportAgent));
    }

    @GetMapping("/priorities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<PriorityDefinitionDto>> getPriorities() {
        return ResponseEntity.ok(priorityClassificationService.getPriorities());
    }

    @GetMapping("/severities")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<SeverityDefinitionDto>> getSeverities() {
        return ResponseEntity.ok(priorityClassificationService.getSeverities());
    }

    @GetMapping("/urgencies")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<UrgencyDefinitionDto>> getUrgencies() {
        return ResponseEntity.ok(priorityClassificationService.getUrgencies());
    }

    @GetMapping("/impacts")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<ImpactDefinitionDto>> getImpacts() {
        return ResponseEntity.ok(priorityClassificationService.getImpacts());
    }

    @PostMapping("/recommend")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<PriorityRecommendationResultDto> recommendPriority(
            @RequestBody Map<String, String> payload) {
        String severity = payload.get("severity");
        String urgency = payload.get("urgency");
        String impact = payload.get("impact");

        PriorityRecommendationResultDto result = priorityClassificationService.recommendPriority(severity, urgency, impact);
        return ResponseEntity.ok(result);
    }

    @PutMapping("/tickets/{reference}")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'SUPPORT_MANAGER', 'ESCALATION_MANAGER', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TicketDto> updateTicketClassification(
            @PathVariable String reference,
            @Valid @RequestBody UpdateTicketClassificationRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {

        String callerEmail = resolveEmail(authentication);
        User user = resolveUser(callerEmail);
        Long callerUserId = user != null ? user.getId() : 1L;
        boolean isSupportAgent = isSupportAgentOrAdmin(authentication);
        String clientIp = resolveClientIp(servletRequest);

        TicketDto updated = supportTicketService.updateTicketClassification(
                reference, request, callerUserId, callerEmail, isSupportAgent, clientIp);
        return ResponseEntity.ok(updated);
    }

    // --- Administrative Configuration Endpoints ---

    @PostMapping("/admin/priorities")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<PriorityDefinitionDto> createPriority(
            @Valid @RequestBody CreateClassificationDefinitionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(priorityClassificationService.createPriority(request));
    }

    @PutMapping("/admin/priorities/{code}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> togglePriorityStatus(
            @PathVariable String code,
            @RequestParam boolean active) {
        priorityClassificationService.toggleActiveStatus("PRIORITY", code, active);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/severities")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SeverityDefinitionDto> createSeverity(
            @Valid @RequestBody CreateClassificationDefinitionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(priorityClassificationService.createSeverity(request));
    }

    @PutMapping("/admin/severities/{code}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> toggleSeverityStatus(
            @PathVariable String code,
            @RequestParam boolean active) {
        priorityClassificationService.toggleActiveStatus("SEVERITY", code, active);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/urgencies")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<UrgencyDefinitionDto> createUrgency(
            @Valid @RequestBody CreateClassificationDefinitionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(priorityClassificationService.createUrgency(request));
    }

    @PutMapping("/admin/urgencies/{code}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> toggleUrgencyStatus(
            @PathVariable String code,
            @RequestParam boolean active) {
        priorityClassificationService.toggleActiveStatus("URGENCY", code, active);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/impacts")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ImpactDefinitionDto> createImpact(
            @Valid @RequestBody CreateClassificationDefinitionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(priorityClassificationService.createImpact(request));
    }

    @PutMapping("/admin/impacts/{code}/status")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> toggleImpactStatus(
            @PathVariable String code,
            @RequestParam boolean active) {
        priorityClassificationService.toggleActiveStatus("IMPACT", code, active);
        return ResponseEntity.noContent().build();
    }

    private boolean isSupportAgentOrAdmin(Authentication authentication) {
        if (authentication == null) return false;
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(a -> a.equals("ROLE_ADMIN") || a.equals("ROLE_SUPER_ADMIN") || a.startsWith("ROLE_SUPPORT_") || a.endsWith("_SPECIALIST") || a.equals("ROLE_ESCALATION_MANAGER") || a.equals("ROLE_CUSTOMER_SUCCESS_MANAGER"));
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

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        } else if (ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip != null ? ip : "127.0.0.1";
    }
}

