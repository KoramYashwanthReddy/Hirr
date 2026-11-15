package com.hyrrapp.modules.support.identity.repository;

import com.hyrrapp.modules.support.identity.entity.SupportAssignmentStatus;
import com.hyrrapp.modules.support.identity.entity.SupportRole;
import com.hyrrapp.modules.support.identity.entity.SupportRoleAssignmentEntity;
import com.hyrrapp.modules.support.identity.entity.SupportScopeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRoleAssignmentRepository extends JpaRepository<SupportRoleAssignmentEntity, Long> {

    Optional<SupportRoleAssignmentEntity> findByAssignmentId(String assignmentId);

    List<SupportRoleAssignmentEntity> findByUserId(Long userId);

    List<SupportRoleAssignmentEntity> findByUserIdAndStatus(Long userId, SupportAssignmentStatus status);

    List<SupportRoleAssignmentEntity> findBySupportRole(SupportRole supportRole);

    List<SupportRoleAssignmentEntity> findBySupportRoleAndStatus(SupportRole supportRole, SupportAssignmentStatus status);

    List<SupportRoleAssignmentEntity> findByStatus(SupportAssignmentStatus status);

    boolean existsByUserIdAndSupportRoleAndScopeTypeAndScopeIdAndStatus(
            Long userId,
            SupportRole supportRole,
            SupportScopeType scopeType,
            String scopeId,
            SupportAssignmentStatus status
    );

    @Query("SELECT s FROM SupportRoleAssignmentEntity s WHERE s.userId = :userId AND s.status = 'ACTIVE' AND (s.expiresAt IS NULL OR s.expiresAt > CURRENT_TIMESTAMP)")
    List<SupportRoleAssignmentEntity> findActiveAssignmentsForUser(@Param("userId") Long userId);
}

