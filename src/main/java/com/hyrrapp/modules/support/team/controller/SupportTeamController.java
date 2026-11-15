package com.hyrrapp.modules.support.team.controller;

import com.hyrrapp.modules.support.team.dto.*;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/teams")
@RequiredArgsConstructor
public class SupportTeamController {

    private final SupportTeamService teamService;

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.canReadTeams()")
    public ResponseEntity<SupportTeamSummaryDto> getSummary() {
        return ResponseEntity.ok(teamService.getSummary());
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canReadTeams()")
    public ResponseEntity<List<SupportTeamDto>> getTeams(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String scopeType,
            @RequestParam(required = false) String department) {
        return ResponseEntity.ok(teamService.getTeams(status, scopeType, department));
    }

    @GetMapping("/{teamId}")
    @PreAuthorize("@supportSecurity.canReadTeams()")
    public ResponseEntity<SupportTeamDto> getTeamById(@PathVariable String teamId) {
        return teamService.getTeamById(teamId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageTeams()")
    public ResponseEntity<SupportTeamDto> createTeam(
            @Valid @RequestBody CreateSupportTeamRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        SupportTeamDto created = teamService.createTeam(request, actingAdmin);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{teamId}")
    @PreAuthorize("@supportSecurity.canManageTeams()")
    public ResponseEntity<SupportTeamDto> updateTeam(
            @PathVariable String teamId,
            @Valid @RequestBody UpdateSupportTeamRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return teamService.updateTeam(teamId, request, actingAdmin)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{teamId}/status")
    @PreAuthorize("@supportSecurity.canManageTeams()")
    public ResponseEntity<SupportTeamDto> updateTeamStatus(
            @PathVariable String teamId,
            @Valid @RequestBody UpdateSupportTeamStatusRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return teamService.updateTeamStatus(teamId, request, actingAdmin)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{teamId}/members")
    @PreAuthorize("@supportSecurity.canReadTeams()")
    public ResponseEntity<List<SupportTeamMembershipDto>> getTeamMembers(
            @PathVariable String teamId,
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(teamService.getTeamMembers(teamId, status));
    }

    @PostMapping("/{teamId}/members")
    @PreAuthorize("@supportSecurity.canManageTeams()")
    public ResponseEntity<SupportTeamMembershipDto> addTeamMember(
            @PathVariable String teamId,
            @Valid @RequestBody AddTeamMemberRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        SupportTeamMembershipDto member = teamService.addTeamMember(teamId, request, actingAdmin);
        return ResponseEntity.status(HttpStatus.CREATED).body(member);
    }

    @PutMapping("/{teamId}/members/{membershipId}/status")
    @PreAuthorize("@supportSecurity.canManageTeams()")
    public ResponseEntity<SupportTeamMembershipDto> updateMemberStatus(
            @PathVariable String teamId,
            @PathVariable String membershipId,
            @Valid @RequestBody UpdateTeamMemberStatusRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return teamService.updateMemberStatus(teamId, membershipId, request, actingAdmin)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{teamId}/audit")
    @PreAuthorize("@supportSecurity.canReadAudits()")
    public ResponseEntity<List<SupportTeamAuditLogDto>> getTeamAuditHistory(@PathVariable String teamId) {
        return ResponseEntity.ok(teamService.getTeamAuditHistory(teamId));
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("@supportSecurity.canReadTeams()")
    public ResponseEntity<List<SupportTeamMembershipDto>> getUserTeamMemberships(@PathVariable Long userId) {
        return ResponseEntity.ok(teamService.getUserTeamMemberships(userId));
    }
}

