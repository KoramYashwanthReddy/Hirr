package com.hyrrapp.modules.billing.permission;

import com.hyrrapp.modules.billing.permission.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.List;
import java.util.Set;

public interface BillingPermissionService {

    List<BillingPermissionCatalogItemDto> getPermissionCatalog();

    EffectiveBillingPermissionsDto getEffectivePermissions(Long companyId, Long targetUserId, Authentication auth);

    List<BillingPermissionAssignmentDto> getAssignments(Long companyId, BillingPermissionAssignmentStatus status, Long memberId, Authentication auth);

    List<BillingPermissionAssignmentDto> grantPermissions(Long companyId, GrantBillingPermissionRequest request, Authentication auth);

    void revokeAssignment(Long companyId, Long assignmentId, RevokeBillingPermissionRequest request, Authentication auth);

    List<BillingPermissionAuditLogDto> getAuditLogs(Long companyId, Authentication auth);

    boolean hasPermission(Long companyId, Long userId, BillingPermission permission);

    void assertPermission(Long companyId, Long userId, BillingPermission permission);

    void invalidateMemberBillingPermissions(Long companyId, Long companyMemberId, String reason);

    Page<SuperAdminBillingDelegateDto> getSuperAdminDelegatesDirectory(String search, Boolean hasHighRisk, Pageable pageable);

    Set<BillingPermission> resolveEffectivePermissions(Long companyId, Long userId);
}
