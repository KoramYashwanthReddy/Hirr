package com.hyrrapp.modules.support.workload.controller;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.workload.dto.AddAgentSkillRequest;
import com.hyrrapp.modules.support.workload.dto.AgentSkillDto;
import com.hyrrapp.modules.support.workload.dto.SupportSkillDto;
import com.hyrrapp.modules.support.workload.dto.VerifySkillRequest;
import com.hyrrapp.modules.support.workload.service.AgentSkillService;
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
public class AgentSkillController {

    private final AgentSkillService skillService;

    public AgentSkillController(AgentSkillService skillService) {
        this.skillService = skillService;
    }

    @GetMapping("/skills")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<SupportSkillDto>> getAllSkills(
            @RequestParam(required = false) String companyScope) {
        List<SupportSkillDto> skills = skillService.getAllSkills(companyScope);
        return ResponseEntity.ok(skills);
    }

    @GetMapping("/agent/me/skills")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<AgentSkillDto>> getMySkills(Authentication authentication) {
        Long agentUserId = resolveUserId(authentication);
        List<AgentSkillDto> skills = skillService.getAgentSkills(agentUserId);
        return ResponseEntity.ok(skills);
    }

    @PostMapping("/agent/me/skills")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentSkillDto> addMySkill(
            @Valid @RequestBody AddAgentSkillRequest request,
            Authentication authentication) {
        Long agentUserId = resolveUserId(authentication);
        AgentSkillDto added = skillService.addAgentSkill(agentUserId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(added);
    }

    @GetMapping("/manager/agents/{agentId}/skills")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<AgentSkillDto>> getAgentSkills(@PathVariable Long agentId) {
        List<AgentSkillDto> skills = skillService.getAgentSkills(agentId);
        return ResponseEntity.ok(skills);
    }

    @PutMapping("/manager/agents/{agentId}/skills/{skillCode}/verify")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AgentSkillDto> verifyAgentSkill(
            @PathVariable Long agentId,
            @PathVariable String skillCode,
            @Valid @RequestBody VerifySkillRequest request,
            Authentication authentication) {
        Long managerUserId = resolveUserId(authentication);
        AgentSkillDto verified = skillService.verifyAgentSkill(agentId, skillCode, request, managerUserId);
        return ResponseEntity.ok(verified);
    }

    @DeleteMapping("/manager/agents/{agentId}/skills/{skillCode}")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> removeAgentSkill(
            @PathVariable Long agentId,
            @PathVariable String skillCode) {
        skillService.removeAgentSkill(agentId, skillCode);
        return ResponseEntity.noContent().build();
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

