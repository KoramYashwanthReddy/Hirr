package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityAuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QualityAuditEventRepository extends JpaRepository<QualityAuditEventEntity, Long> {

    List<QualityAuditEventEntity> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, String entityId);

    Page<QualityAuditEventEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

