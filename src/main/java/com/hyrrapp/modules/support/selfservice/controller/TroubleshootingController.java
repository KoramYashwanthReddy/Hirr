package com.hyrrapp.modules.support.selfservice.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.selfservice.dto.*;
import com.hyrrapp.modules.support.selfservice.service.TroubleshootingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/self-service")
@RequiredArgsConstructor
public class TroubleshootingController {

    private final TroubleshootingService troubleshootingService;

    @GetMapping("/flows")
    public ResponseEntity<List<TroubleshootingFlowDto>> getEligibleFlows(
            @RequestParam(required = false) String context,
            @RequestParam(required = false) String issueType,
            Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(troubleshootingService.getEligibleFlows(context, issueType, user));
    }

    @GetMapping("/flows/{flowId}")
    public ResponseEntity<TroubleshootingFlowDto> getFlowDetail(
            @PathVariable String flowId,
            Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(troubleshootingService.getFlowDetail(flowId, user));
    }

    @PostMapping("/sessions")
    public ResponseEntity<TroubleshootingSessionDto> startSession(
            @Valid @RequestBody StartTroubleshootingSessionRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        String clientIp = resolveClientIp(servletRequest);
        TroubleshootingSessionDto session = troubleshootingService.startSession(request, user, clientIp);
        return ResponseEntity.status(HttpStatus.CREATED).body(session);
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<TroubleshootingSessionDto> getSession(
            @PathVariable String sessionId,
            Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(troubleshootingService.getSession(sessionId, user));
    }

    @PostMapping("/sessions/{sessionId}/answers")
    public ResponseEntity<TroubleshootingSessionDto> submitAnswer(
            @PathVariable String sessionId,
            @Valid @RequestBody SubmitSessionAnswerRequest request,
            Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(troubleshootingService.submitAnswer(sessionId, request, user));
    }

    @PostMapping("/sessions/{sessionId}/resume")
    public ResponseEntity<TroubleshootingSessionDto> resumeSession(
            @PathVariable String sessionId,
            Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(troubleshootingService.resumeSession(sessionId, user));
    }

    @PostMapping("/sessions/{sessionId}/complete")
    public ResponseEntity<TroubleshootingSessionDto> completeSession(
            @PathVariable String sessionId,
            Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(troubleshootingService.completeSession(sessionId, user));
    }

    @PostMapping("/sessions/{sessionId}/resolution")
    public ResponseEntity<TroubleshootingSessionDto> recordResolution(
            @PathVariable String sessionId,
            @Valid @RequestBody RecordResolutionRequest request,
            Authentication authentication) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        return ResponseEntity.ok(troubleshootingService.recordResolution(sessionId, request, user));
    }

    @PostMapping("/sessions/{sessionId}/escalate")
    public ResponseEntity<TroubleshootingSessionDto> escalateToSupport(
            @PathVariable String sessionId,
            @RequestBody(required = false) EscalateSessionRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        UserPrincipal user = resolveUserPrincipal(authentication);
        String clientIp = resolveClientIp(servletRequest);
        return ResponseEntity.ok(troubleshootingService.escalateToSupport(sessionId, request, user, clientIp));
    }

    private UserPrincipal resolveUserPrincipal(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal up) {
            return up;
        }
        return null;
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isBlank() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        return (ip != null && ip.contains(",")) ? ip.split(",")[0].trim() : ip;
    }
}

