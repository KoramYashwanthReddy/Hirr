package com.hyrrapp.modules.support.assignment.controller;

import com.hyrrapp.modules.support.assignment.dto.EligibleAgentDto;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support")
public class SupportEligibleAgentsController {

    private final SupportAssignmentService supportAssignmentService;

    public SupportEligibleAgentsController(SupportAssignmentService supportAssignmentService) {
        this.supportAssignmentService = supportAssignmentService;
    }

    @GetMapping("/queues/{queueId}/eligible-agents")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<EligibleAgentDto>> getEligibleAgentsForQueue(
            @PathVariable String queueId,
            @RequestParam(required = false) String companyScope) {
        List<EligibleAgentDto> agents = supportAssignmentService.getEligibleAgents(queueId, companyScope);
        return ResponseEntity.ok(agents);
    }

    @GetMapping("/agents/eligible")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<EligibleAgentDto>> getAllEligibleAgents(
            @RequestParam(required = false) String queueId,
            @RequestParam(required = false) String companyScope) {
        List<EligibleAgentDto> agents = supportAssignmentService.getEligibleAgents(queueId, companyScope);
        return ResponseEntity.ok(agents);
    }
}

