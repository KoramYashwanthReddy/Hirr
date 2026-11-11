package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.repository;

import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.entity.PrivilegedActionApprovalRequestEntity;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.ApprovalRequestStatus;
import com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.enums.PrivilegedActionType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PrivilegedActionApprovalRequestRepository extends
        JpaRepository<PrivilegedActionApprovalRequestEntity, Long>,
        JpaSpecificationExecutor<PrivilegedActionApprovalRequestEntity> {

    Optional<PrivilegedActionApprovalRequestEntity> findByRequestReference(String requestReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PrivilegedActionApprovalRequestEntity r WHERE r.requestReference = :requestReference")
    Optional<PrivilegedActionApprovalRequestEntity> findWithLockByRequestReference(@Param("requestReference") String requestReference);

    List<PrivilegedActionApprovalRequestEntity> findByStatusOrderByCreatedAtDesc(ApprovalRequestStatus status);

    List<PrivilegedActionApprovalRequestEntity> findByCompanyIdAndStatusOrderByCreatedAtDesc(Long companyId, ApprovalRequestStatus status);

    List<PrivilegedActionApprovalRequestEntity> findByRequesterUserIdOrderByCreatedAtDesc(Long requesterUserId);

    long countByStatus(ApprovalRequestStatus status);

    long countByCompanyIdAndStatus(Long companyId, ApprovalRequestStatus status);

    @Query("SELECT COUNT(r) FROM PrivilegedActionApprovalRequestEntity r WHERE r.status = 'PENDING_APPROVAL' AND r.requesterUserId <> :userId")
    long countPendingAwaitingDecisionByOtherUser(@Param("userId") Long userId);

    @Query("SELECT COUNT(r) FROM PrivilegedActionApprovalRequestEntity r WHERE r.companyId = :companyId AND r.status = 'PENDING_APPROVAL' AND r.requesterUserId <> :userId")
    long countCompanyPendingAwaitingDecisionByOtherUser(@Param("companyId") Long companyId, @Param("userId") Long userId);

    boolean existsByActionTypeAndTargetEntityIdAndStatus(
            PrivilegedActionType actionType,
            String targetEntityId,
            ApprovalRequestStatus status
    );
}

