package com.hyrrapp.modules.support.department.controller;

import com.hyrrapp.modules.support.department.dto.*;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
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
@RequestMapping("/api/v1/support/departments")
@RequiredArgsConstructor
public class SupportDepartmentController {

    private final SupportDepartmentService departmentService;

    @GetMapping("/summary")
    @PreAuthorize("@supportSecurity.canReadDepartments()")
    public ResponseEntity<DepartmentSummaryDto> getSummary() {
        return ResponseEntity.ok(departmentService.getSummary());
    }

    @GetMapping
    @PreAuthorize("@supportSecurity.canReadDepartments()")
    public ResponseEntity<List<SupportDepartmentDto>> listDepartments(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String scopeType,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(departmentService.listDepartments(status, scopeType, search));
    }

    @GetMapping("/{departmentId}")
    @PreAuthorize("@supportSecurity.canReadDepartments()")
    public ResponseEntity<SupportDepartmentDto> getDepartmentById(@PathVariable String departmentId) {
        return departmentService.getDepartmentById(departmentId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    @PreAuthorize("@supportSecurity.canManageDepartments()")
    public ResponseEntity<SupportDepartmentDto> createDepartment(
            @Valid @RequestBody CreateDepartmentRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        SupportDepartmentDto created = departmentService.createDepartment(request, actingAdmin);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{departmentId}")
    @PreAuthorize("@supportSecurity.canManageDepartments()")
    public ResponseEntity<SupportDepartmentDto> updateDepartment(
            @PathVariable String departmentId,
            @Valid @RequestBody UpdateDepartmentRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return departmentService.updateDepartment(departmentId, request, actingAdmin)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{departmentId}/status")
    @PreAuthorize("@supportSecurity.canManageDepartments()")
    public ResponseEntity<SupportDepartmentDto> updateDepartmentStatus(
            @PathVariable String departmentId,
            @Valid @RequestBody UpdateDepartmentStatusRequest request,
            Authentication authentication) {
        String actingAdmin = authentication != null ? authentication.getName() : "admin@hyrrapp.com";
        return departmentService.updateDepartmentStatus(departmentId, request, actingAdmin)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{departmentId}/teams")
    @PreAuthorize("@supportSecurity.canReadDepartments()")
    public ResponseEntity<List<SupportTeamDto>> getDepartmentTeams(@PathVariable String departmentId) {
        return ResponseEntity.ok(departmentService.getDepartmentTeams(departmentId));
    }

    @GetMapping("/{departmentId}/queues")
    @PreAuthorize("@supportSecurity.canReadDepartments()")
    public ResponseEntity<List<SupportQueueDto>> getDepartmentQueues(@PathVariable String departmentId) {
        return ResponseEntity.ok(departmentService.getDepartmentQueues(departmentId));
    }
}

