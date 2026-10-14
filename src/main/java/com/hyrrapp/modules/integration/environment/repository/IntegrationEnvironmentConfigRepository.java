package com.hyrrapp.modules.integration.environment.repository;

import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironmentConfig;
import com.hyrrapp.modules.integration.environment.model.ConfigLifecycleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationEnvironmentConfigRepository extends JpaRepository<IntegrationEnvironmentConfig, Long> {

    Optional<IntegrationEnvironmentConfig> findByEnvironmentIdAndInstanceIdAndIsActiveTrue(Long environmentId, Long instanceId);

    List<IntegrationEnvironmentConfig> findByEnvironmentIdAndInstanceIdOrderByConfigVersionDesc(Long environmentId, Long instanceId);

    Optional<IntegrationEnvironmentConfig> findByEnvironmentIdAndInstanceIdAndConfigVersion(Long environmentId, Long instanceId, Integer configVersion);

    List<IntegrationEnvironmentConfig> findByEnvironmentIdAndIsActiveTrue(Long environmentId);

    List<IntegrationEnvironmentConfig> findByEnvironmentId(Long environmentId);

    List<IntegrationEnvironmentConfig> findByInstanceId(Long instanceId);

    @Query("SELECT MAX(c.configVersion) FROM IntegrationEnvironmentConfig c WHERE c.environmentId = :envId AND c.instanceId = :instanceId")
    Integer findMaxVersion(@Param("envId") Long environmentId, @Param("instanceId") Long instanceId);

    @Query("SELECT c FROM IntegrationEnvironmentConfig c WHERE c.environmentId = :envId AND c.instanceId = :instanceId ORDER BY c.id DESC LIMIT 1")
    Optional<IntegrationEnvironmentConfig> findLatestByEnvironmentIdAndInstanceId(@Param("envId") Long environmentId, @Param("instanceId") Long instanceId);

    List<IntegrationEnvironmentConfig> findByInstanceIdAndIsActiveTrue(Long instanceId);
}
