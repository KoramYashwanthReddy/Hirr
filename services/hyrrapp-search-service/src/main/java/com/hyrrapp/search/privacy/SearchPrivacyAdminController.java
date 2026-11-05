package com.hyrrapp.search.privacy;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.document.SearchEntityType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Privileged administrative controller for search data privacy, GDPR user erasure,
 * tenant data purge, and tombstone lifecycle management (Module 44).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/admin/privacy")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class SearchPrivacyAdminController {

    private final SearchDataDeletionService deletionService;
    private final SearchTombstoneRepository tombstoneRepository;

    @PostMapping("/purge/user/{userId}")
    public ResponseEntity<ApiResponse<UserPurgeOutcome>> purgeUser(
            @PathVariable("userId") Long userId,
            @RequestParam(required = false, defaultValue = "ADMIN_GDPR_PURGE") String reason) {

        log.info("Admin initiated privacy purge for userId={}, reason={}", userId, reason);
        UserPurgeOutcome outcome = deletionService.purgeUserData(userId, reason);
        return ResponseEntity.ok(ApiResponse.success("User search and privacy data purged successfully", outcome));
    }

    @PostMapping("/purge/tenant/{tenantId}")
    public ResponseEntity<ApiResponse<TenantPurgeOutcome>> purgeTenant(
            @PathVariable("tenantId") Long tenantId,
            @RequestParam(required = false, defaultValue = "ADMIN_TENANT_PURGE") String reason) {

        log.info("Admin initiated search purge for tenantId={}, reason={}", tenantId, reason);
        TenantPurgeOutcome outcome = deletionService.purgeTenantData(tenantId, reason);
        return ResponseEntity.ok(ApiResponse.success("Tenant search data purged successfully", outcome));
    }

    @GetMapping("/tombstones/{entityType}/{entityId}")
    public ResponseEntity<ApiResponse<SearchTombstone>> getTombstone(
            @PathVariable("entityType") String entityTypeStr,
            @PathVariable("entityId") Long entityId) {

        SearchEntityType entityType = SearchEntityType.fromCode(entityTypeStr);
        return tombstoneRepository.findByEntityTypeAndEntityId(entityType, entityId)
                .map(t -> ResponseEntity.ok(ApiResponse.success("Tombstone retrieved", t)))
                .orElseGet(() -> ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND)
                        .body(ApiResponse.error("NOT_FOUND", "No tombstone exists for " + entityType + ":" + entityId)));
    }

    @PostMapping("/tombstones/prune")
    public ResponseEntity<ApiResponse<Integer>> pruneTombstones() {
        int pruned = deletionService.pruneExpiredTombstones();
        return ResponseEntity.ok(ApiResponse.success("Expired tombstones pruned successfully", pruned));
    }
}

