package com.hyrrapp.modules.jobs.postlaunch.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.postlaunch.dto.CreateDefectRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.DefectDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.UpdateDefectStatusRequest;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectSeverity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import com.hyrrapp.modules.jobs.postlaunch.service.TrustedJobSearchDefectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/jobs/defects")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class TrustedJobSearchDefectController {

    private final TrustedJobSearchDefectService defectService;

    @PostMapping
    public ResponseEntity<ApiResponse<DefectDto>> createDefect(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CreateDefectRequest request) {

        String reporter = userPrincipal != null ? userPrincipal.getEmail() : "admin@hyrrapp.com";
        DefectDto created = defectService.createDefect(request, reporter);
        return ResponseEntity.ok(ApiResponse.success("Defect recorded successfully", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<DefectDto>>> getDefects(
            @RequestParam(required = false) DefectStatus status,
            @RequestParam(required = false) DefectSeverity severity,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        Page<DefectDto> page = defectService.getDefects(status, severity, pageable);
        return ResponseEntity.ok(ApiResponse.success("Defects retrieved successfully", page));
    }

    @GetMapping("/{defectRef}")
    public ResponseEntity<ApiResponse<DefectDto>> getDefectByRef(@PathVariable String defectRef) {
        DefectDto defect = defectService.getDefectByRef(defectRef);
        return ResponseEntity.ok(ApiResponse.success("Defect details retrieved successfully", defect));
    }

    @PatchMapping("/{defectRef}/status")
    public ResponseEntity<ApiResponse<DefectDto>> updateDefectStatus(
            @PathVariable String defectRef,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody UpdateDefectStatusRequest request) {

        String actor = userPrincipal != null ? userPrincipal.getEmail() : "admin@hyrrapp.com";
        DefectDto updated = defectService.updateDefectStatus(defectRef, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Defect status updated successfully", updated));
    }
}

