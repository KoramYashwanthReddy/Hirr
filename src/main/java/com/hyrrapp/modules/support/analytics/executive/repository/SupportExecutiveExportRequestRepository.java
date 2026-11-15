package com.hyrrapp.modules.support.analytics.executive.repository;

import com.hyrrapp.modules.support.analytics.executive.entity.SupportExecutiveExportRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportExecutiveExportRequestRepository extends JpaRepository<SupportExecutiveExportRequestEntity, Long> {

    Optional<SupportExecutiveExportRequestEntity> findByExportId(String exportId);

    List<SupportExecutiveExportRequestEntity> findByRequestedByIdOrderByCreatedAtDesc(Long requestedById);

    List<SupportExecutiveExportRequestEntity> findByCompanyScopeOrderByCreatedAtDesc(String companyScope);

    List<SupportExecutiveExportRequestEntity> findByStatusOrderByCreatedAtDesc(String status);
}

