package com.hyrrapp.modules.billing.permission.repository;

import com.hyrrapp.modules.billing.permission.BillingPermission;
import com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentEntity;
import com.hyrrapp.modules.billing.permission.BillingPermissionAssignmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface BillingPermissionAssignmentRepository extends JpaRepository<BillingPermissionAssignmentEntity, Long> {

    List<BillingPermissionAssignmentEntity> findByCompanyIdAndUserIdAndStatus(Long companyId, Long userId, BillingPermissionAssignmentStatus status);

    List<BillingPermissionAssignmentEntity> findByCompanyIdAndStatus(Long companyId, BillingPermissionAssignmentStatus status);

    List<BillingPermissionAssignmentEntity> findByCompanyId(Long companyId);

    List<BillingPermissionAssignmentEntity> findByCompanyMemberId(Long companyMemberId);

    List<BillingPermissionAssignmentEntity> findByCompanyMemberIdAndStatus(Long companyMemberId, BillingPermissionAssignmentStatus status);

    Optional<BillingPermissionAssignmentEntity> findByCompanyIdAndUserIdAndPermissionAndStatus(
            Long companyId, Long userId, BillingPermission permission, BillingPermissionAssignmentStatus status);

    Optional<BillingPermissionAssignmentEntity> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndUserIdAndPermissionAndStatus(
            Long companyId, Long userId, BillingPermission permission, BillingPermissionAssignmentStatus status);

    List<BillingPermissionAssignmentEntity> findByStatusAndExpiresAtBefore(
            BillingPermissionAssignmentStatus status, LocalDateTime cutoff);
}
