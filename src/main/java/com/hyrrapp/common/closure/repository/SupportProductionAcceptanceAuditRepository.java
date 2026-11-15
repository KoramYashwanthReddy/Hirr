package com.hyrrapp.common.closure.repository;

import com.hyrrapp.common.closure.entity.SupportProductionAcceptanceAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportProductionAcceptanceAuditRepository extends JpaRepository<SupportProductionAcceptanceAuditEntity, String> {
    Optional<SupportProductionAcceptanceAuditEntity> findByDomainId(String domainId);
    List<SupportProductionAcceptanceAuditEntity> findByStatus(String status);
}

