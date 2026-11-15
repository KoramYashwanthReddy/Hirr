package com.hyrrapp.common.release.repository;

import com.hyrrapp.common.release.entity.SupportReleaseAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportReleaseAuditRepository extends JpaRepository<SupportReleaseAuditEventEntity, Long> {

    Optional<SupportReleaseAuditEventEntity> findByAuditId(String auditId);

    List<SupportReleaseAuditEventEntity> findByReleaseIdOrderByTimestampDesc(String releaseId);

    List<SupportReleaseAuditEventEntity> findAllByOrderByTimestampDesc();
}

