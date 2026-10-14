package com.hyrrapp.modules.integration.imports.controller;

import com.hyrrapp.common.api.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.imports.dto.ImportItemDto;
import com.hyrrapp.modules.integration.imports.repository.ImportItemRepository;
import com.hyrrapp.modules.integration.service.IntegrationInstanceService;
import com.hyrrapp.modules.integration.sync.repository.SynchronizationRunRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/v1/integrations/instances/{instanceId}/sync-runs/{runId}")
public class ImportHistoryController {
    private final IntegrationInstanceService instanceService;
    private final SynchronizationRunRepository runRepository;
    private final ImportItemRepository itemRepository;

    @GetMapping("/import-items")
    public ResponseEntity<ApiResponse<PageResponse<ImportItemDto>>> items(@AuthenticationPrincipal UserPrincipal principal,
                                                                           @PathVariable Long instanceId, @PathVariable Long runId,
                                                                           @PageableDefault(size = 25, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        instanceService.getInstanceById(principal, instanceId);
        runRepository.findByIdAndInstanceId(runId, instanceId).orElseThrow(() -> new IllegalArgumentException("Synchronization run not found"));
        Pageable safe = PageRequest.of(Math.max(0, pageable.getPageNumber()), Math.min(100, Math.max(1, pageable.getPageSize())), pageable.getSort());
        return ResponseEntity.ok(ApiResponse.success("Import history retrieved", PageResponse.of(itemRepository.findByRunId(runId, safe), ImportItemDto::from)));
    }
}
