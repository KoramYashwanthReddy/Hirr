package com.hyrrapp.common.orchestration.repository;

import com.hyrrapp.common.orchestration.entity.SupportContainerServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportContainerServiceRepository extends JpaRepository<SupportContainerServiceEntity, Long> {
    Optional<SupportContainerServiceEntity> findByServiceId(String serviceId);
    boolean existsByServiceId(String serviceId);
    List<SupportContainerServiceEntity> findByClusterId(String clusterId);
    List<SupportContainerServiceEntity> findByTargetEnvironment(String targetEnvironment);
}

