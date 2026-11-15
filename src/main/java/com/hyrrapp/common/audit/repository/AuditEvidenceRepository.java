package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditEvidenceRepository extends JpaRepository<AuditEvidenceEntity, Long> {

    Optional<AuditEvidenceEntity> findByEvidenceId(String evidenceId);

    List<AuditEvidenceEntity> findByCompanyId(Long companyId);

    List<AuditEvidenceEntity> findByCompanyScope(String companyScope);

    List<AuditEvidenceEntity> findByLifecycleStatus(String lifecycleStatus);

    List<AuditEvidenceEntity> findAllByOrderByCreatedAtDesc();
}

