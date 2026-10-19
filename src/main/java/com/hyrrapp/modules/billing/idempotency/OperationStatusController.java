package com.hyrrapp.modules.billing.idempotency;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

/**
 * Tenant-scoped operational status endpoint for query of long-running or retryable operations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/operations")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class OperationStatusController {

    private final IdempotencyService idempotencyService;
    private final CompanyMemberRepository companyMemberRepository;

    @GetMapping("/{operationId}")
    public ResponseEntity<ApiResponse<OperationStatusResponseDto>> getOperationStatus(
            @PathVariable String operationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Optional<BillingIdempotencyEntity> entityOpt = Optional.empty();

        // 1. Check if ID is numeric
        try {
            Long numericId = Long.parseLong(operationId);
            entityOpt = idempotencyService.findById(numericId);
        } catch (NumberFormatException ignored) {
            // Not a numeric record ID, treat as idempotency key
        }

        // 2. Fallback to lookup by key
        if (entityOpt.isEmpty()) {
            List<Long> activeCompanyIds = userPrincipal != null && userPrincipal.getId() != null
                    ? companyMemberRepository.findByUserId(userPrincipal.getId()).stream()
                            .map(m -> m.getCompany().getId())
                            .toList()
                    : List.of();

            for (Long compId : activeCompanyIds) {
                entityOpt = idempotencyService.findByScopeAndKey("ACCOUNT:" + compId, operationId);
                if (entityOpt.isPresent()) break;
            }

            if (entityOpt.isEmpty()) {
                entityOpt = idempotencyService.findByScopeAndKey("GLOBAL", operationId);
            }
        }

        if (entityOpt.isEmpty()) {
            throw new ResourceNotFoundException("Operation not found with identifier: " + operationId);
        }

        BillingIdempotencyEntity entity = entityOpt.get();

        // 3. Enforce tenant isolation
        boolean isSuperAdmin = userPrincipal != null && userPrincipal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));

        if (!isSuperAdmin && entity.getBillingAccountId() != null) {
            boolean matchesTenant = false;
            if (userPrincipal != null && userPrincipal.getId() != null) {
                matchesTenant = companyMemberRepository.findByUserId(userPrincipal.getId()).stream()
                        .anyMatch(m -> m.getCompany() != null && entity.getBillingAccountId().equals(m.getCompany().getId()));
            }
            if (!matchesTenant) {
                log.warn("Unauthorized access attempt to operation {} by user {}", entity.getId(),
                        userPrincipal != null ? userPrincipal.getUsername() : "anonymous");
                throw new AccessDeniedException("Access denied: You do not have permission to view this operation.");
            }
        }

        // 4. Map to sanitized response DTO
        OperationStatusResponseDto dto = OperationStatusResponseDto.builder()
                .id(entity.getId())
                .idempotencyKey(entity.getIdempotencyKey())
                .scope(entity.getScope())
                .billingAccountId(entity.getBillingAccountId())
                .operationType(entity.getOperationType())
                .status(entity.getStatus())
                .resourceId(entity.getResourceId())
                .attemptCount(entity.getAttemptCount())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .completedAt(entity.getCompletedAt())
                .errorCategory(entity.getErrorCategory())
                .errorMessage(entity.getErrorMessage())
                .responsePayload(entity.getResponsePayload())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Operation status retrieved", dto));
    }
}
