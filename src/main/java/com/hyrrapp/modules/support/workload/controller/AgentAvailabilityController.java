package com.hyrrapp.modules.support.workload.controller;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.workload.dto.AgentAvailabilityDto;
import com.hyrrapp.modules.support.workload.dto.UpdateAvailabilityRequest;
import com.hyrrapp.modules.support.workload.dto.UpdateCapacityRequest;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/support")
public class AgentAvailabilityController {

    private final AgentAvailabilityService availabilityService;

    public AgentAvailabilityController(AgentAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping("/agent/me/availability")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentAvailabilityDto> getMyAvailability(Authentication authentication) {
        Long agentUserId = resolveUserId(authentication);
        AgentAvailabilityDto dto = availabilityService.getAgentAvailability(agentUserId);
        return ResponseEntity.ok(dto);
    }

    @PutMapping("/agent/me/availability")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentAvailabilityDto> updateMyAvailability(
            @Valid @RequestBody UpdateAvailabilityRequest request,
            Authentication authentication) {
        Long agentUserId = resolveUserId(authentication);
        AgentAvailabilityDto updated = availabilityService.updateMyAvailability(agentUserId, request);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/manager/agents/availability")
    @PreAuthorize("hasAnyRole('SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ESCALATION_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<AgentAvailabilityDto>> getTeamAvailability(
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {
        List<AgentAvailabilityDto> list = availabilityService.getAllAgentAvailabilities(companyScope);
        return ResponseEntity.ok(list);
    }

    @PutMapping("/manager/agents/{agentId}/availability")
    @PreAuthorize("hasAnyRole('SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentAvailabilityDto> updateAgentAvailability(
            @PathVariable Long agentId,
            @Valid @RequestBody UpdateAvailabilityRequest request,
            Authentication authentication) {
        Long managerUserId = resolveUserId(authentication);
        AgentAvailabilityDto updated = availabilityService.updateAgentAvailability(agentId, request, managerUserId);
        return ResponseEntity.ok(updated);
    }

    @PutMapping("/manager/agents/{agentId}/capacity")
    @PreAuthorize("hasAnyRole('SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentAvailabilityDto> updateAgentCapacity(
            @PathVariable Long agentId,
            @Valid @RequestBody UpdateCapacityRequest request,
            Authentication authentication) {
        Long managerUserId = resolveUserId(authentication);
        AgentAvailabilityDto updated = availabilityService.updateAgentCapacity(agentId, request, managerUserId);
        return ResponseEntity.ok(updated);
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

