package com.hyrrapp.common.closure.repository;

import com.hyrrapp.common.closure.entity.SupportClosureAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportClosureAuditRepository extends JpaRepository<SupportClosureAuditEntity, String> {
    List<SupportClosureAuditEntity> findByEntityType(String entityType);
    List<SupportClosureAuditEntity> findAllByOrderByCreatedAtDesc();
}

