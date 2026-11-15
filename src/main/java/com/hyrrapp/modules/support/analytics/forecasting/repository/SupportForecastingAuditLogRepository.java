package com.hyrrapp.modules.support.analytics.forecasting.repository;

import com.hyrrapp.modules.support.analytics.forecasting.entity.SupportForecastingAuditLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportForecastingAuditLogRepository extends JpaRepository<SupportForecastingAuditLogEntity, Long> {

    Optional<SupportForecastingAuditLogEntity> findByEventId(String eventId);

    List<SupportForecastingAuditLogEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);

    List<SupportForecastingAuditLogEntity> findByDomainOrderByCreatedAtDesc(String domain);
}

