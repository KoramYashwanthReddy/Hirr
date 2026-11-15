package com.hyrrapp.modules.support.identity.repository;

import com.hyrrapp.modules.support.identity.entity.SupportRoleAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRoleAuditLogRepository extends JpaRepository<SupportRoleAuditLogEntity, Long> {

    Optional<SupportRoleAuditLogEntity> findByAuditId(String auditId);

    List<SupportRoleAuditLogEntity> findByAssignmentIdOrderByTimestampDesc(String assignmentId);

    List<SupportRoleAuditLogEntity> findByUserIdOrderByTimestampDesc(Long userId);
}

