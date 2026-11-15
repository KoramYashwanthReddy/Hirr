package com.hyrrapp.modules.support.analytics.bi.repository;

import com.hyrrapp.modules.support.analytics.bi.entity.SupportBiExportJobEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBiExportJobRepository extends JpaRepository<SupportBiExportJobEntity, Long> {
    Optional<SupportBiExportJobEntity> findByExportJobId(String exportJobId);
    Optional<SupportBiExportJobEntity> findByIdempotencyKey(String idempotencyKey);
    List<SupportBiExportJobEntity> findByCompanyScopeOrderByCreatedAtDesc(String companyScope);
}

