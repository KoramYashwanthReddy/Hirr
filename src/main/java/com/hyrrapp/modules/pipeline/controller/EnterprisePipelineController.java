package com.hyrrapp.modules.pipeline.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.pipeline.dto.EnterprisePipelineDtos.*;
import com.hyrrapp.modules.pipeline.service.EnterprisePipelineService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/pipelines", "/api/pipelines"})
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class EnterprisePipelineController {

    private final EnterprisePipelineService pipelineService;

    @GetMapping("/domains")
    public ResponseEntity<ApiResponse<List<PipelineDomainOption>>> getAuthorizedDomains(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Authorized pipeline domains retrieved successfully",
                pipelineService.getAuthorizedDomains(principal)
        ));
    }

    @GetMapping("/board")
    public ResponseEntity<ApiResponse<EnterprisePipelineBoardResponse>> getBoard(
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String priority,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Enterprise pipeline board retrieved successfully",
                pipelineService.getBoard(principal, domain, jobId, search, priority)
        ));
    }

    @PostMapping("/transition")
    public ResponseEntity<ApiResponse<PipelineCardDto>> transitionStage(
            @Valid @RequestBody PipelineTransitionRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Pipeline stage transitioned successfully",
                pipelineService.transition(principal, request)
        ));
    }
}
