package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.CustomerExperienceAuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CustomerExperienceAuditEventRepository extends JpaRepository<CustomerExperienceAuditEventEntity, Long> {
    List<CustomerExperienceAuditEventEntity> findByEntityTypeAndEntityIdOrderByCreatedAtDesc(String entityType, String entityId);
    Page<CustomerExperienceAuditEventEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

