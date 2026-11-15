package com.hyrrapp.modules.support.audit.repository;

import com.hyrrapp.modules.support.audit.entity.SupportAuditRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportAuditRunRepository extends JpaRepository<SupportAuditRunEntity, Long> {

    Optional<SupportAuditRunEntity> findByRunId(String runId);

    Optional<SupportAuditRunEntity> findFirstByOrderByStartedAtDesc();

    List<SupportAuditRunEntity> findAllByOrderByStartedAtDesc();
}

