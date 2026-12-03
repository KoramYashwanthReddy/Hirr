package com.hyrrapp.modules.support.inventory.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.support.inventory.dto.IamInventoryDtos;
import com.hyrrapp.modules.support.inventory.service.IamInventoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/iam-inventory")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN')")
public class IamInventoryController {
    private final IamInventoryService service;

    @GetMapping("/current")
    public ResponseEntity<ApiResponse<IamInventoryDtos.SnapshotDetails>> current() {
        return ResponseEntity.ok(ApiResponse.success("IAM inventory snapshot retrieved", service.getCurrent()));
    }

    @GetMapping("/snapshots")
    public ResponseEntity<ApiResponse<List<IamInventoryDtos.SnapshotSummary>>> snapshots() {
        return ResponseEntity.ok(ApiResponse.success("IAM inventory snapshots retrieved", service.getSnapshots()));
    }

    @GetMapping("/comparison")
    public ResponseEntity<ApiResponse<IamInventoryDtos.Comparison>> comparison() {
        return ResponseEntity.ok(ApiResponse.success("IAM inventory comparison retrieved", service.compareCurrent()));
    }

    @PostMapping("/manifests")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<IamInventoryDtos.SnapshotDetails>> ingest(
            @Valid @RequestBody IamInventoryDtos.ManifestRequest request, Authentication authentication) {
        String actor = authentication == null ? "authenticated-operator" : authentication.getName();
        return ResponseEntity.ok(ApiResponse.success("IAM inventory manifest ingested", service.ingest(actor, request)));
    }
}
