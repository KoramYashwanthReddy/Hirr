package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.ImprovementAuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ImprovementAuditEventRepository extends JpaRepository<ImprovementAuditEventEntity, Long> {

    List<ImprovementAuditEventEntity> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, String entityId);

    Page<ImprovementAuditEventEntity> findByEntityTypeOrderByCreatedAtDesc(String entityType, Pageable pageable);
}

