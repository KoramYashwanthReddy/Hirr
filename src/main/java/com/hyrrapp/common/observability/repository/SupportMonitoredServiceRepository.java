package com.hyrrapp.common.observability.repository;

import com.hyrrapp.common.observability.entity.SupportMonitoredServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportMonitoredServiceRepository extends JpaRepository<SupportMonitoredServiceEntity, Long> {

    Optional<SupportMonitoredServiceEntity> findByServiceId(String serviceId);

    List<SupportMonitoredServiceEntity> findByHealthStatus(String healthStatus);

    List<SupportMonitoredServiceEntity> findByEnvironment(String environment);
}

