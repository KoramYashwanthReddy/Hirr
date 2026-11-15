package com.hyrrapp.modules.support.workload.controller;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.workload.dto.AgentWorkloadDto;
import com.hyrrapp.modules.support.workload.dto.AssignmentRecommendationDto;
import com.hyrrapp.modules.support.workload.dto.TeamWorkloadSummaryDto;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/support")
public class AgentWorkloadController {

    private final AgentWorkloadService workloadService;

    public AgentWorkloadController(AgentWorkloadService workloadService) {
        this.workloadService = workloadService;
    }

    @GetMapping("/agent/me/workload")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentWorkloadDto> getMyWorkload(Authentication authentication) {
        Long agentUserId = resolveUserId(authentication);
        AgentWorkloadDto workload = workloadService.getAgentWorkload(agentUserId);
        return ResponseEntity.ok(workload);
    }

    @GetMapping("/manager/workload")
    @PreAuthorize("hasAnyRole('SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ESCALATION_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TeamWorkloadSummaryDto> getTeamWorkload(
            @RequestParam(required = false) String companyScope) {
        TeamWorkloadSummaryDto summary = workloadService.getTeamWorkloadSummary(companyScope);
        return ResponseEntity.ok(summary);
    }

    @GetMapping("/tickets/{ticketReference}/assignment-recommendations")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AssignmentRecommendationDto> getAssignmentRecommendations(
            @PathVariable String ticketReference) {
        AssignmentRecommendationDto recommendations = workloadService.getAssignmentRecommendations(ticketReference);
        return ResponseEntity.ok(recommendations);
    }

    private Long resolveUserId(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal) {
            return ((UserPrincipal) auth.getPrincipal()).getId();
        }
        return 101L;
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(BadRequestException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", ex.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
    }
}

