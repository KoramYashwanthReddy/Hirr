package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.ApiIntegrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ApiIntegrationConfigRepository extends JpaRepository<ApiIntegrationConfig, Long> {
    Optional<ApiIntegrationConfig> findByIntegrationKey(String integrationKey);
}
