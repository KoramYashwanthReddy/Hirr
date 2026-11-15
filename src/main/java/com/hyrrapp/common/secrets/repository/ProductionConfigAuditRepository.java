package com.hyrrapp.common.secrets.repository;

import com.hyrrapp.common.secrets.entity.ProductionConfigAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductionConfigAuditRepository extends JpaRepository<ProductionConfigAuditEntity, Long> {
    Optional<ProductionConfigAuditEntity> findByAuditId(String auditId);
    Optional<ProductionConfigAuditEntity> findByConfigKeyAndEnvironment(String configKey, String environment);
    List<ProductionConfigAuditEntity> findByEnvironmentOrderByCheckedAtDesc(String environment);
    List<ProductionConfigAuditEntity> findByIsCompliant(Boolean isCompliant);
}

