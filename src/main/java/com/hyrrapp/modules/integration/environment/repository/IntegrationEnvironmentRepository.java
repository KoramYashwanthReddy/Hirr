package com.hyrrapp.modules.integration.environment.repository;

import com.hyrrapp.modules.integration.environment.entity.IntegrationEnvironment;
import com.hyrrapp.modules.integration.environment.model.EnvironmentLifecycleStatus;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationEnvironmentRepository extends JpaRepository<IntegrationEnvironment, Long> {

    List<IntegrationEnvironment> findByScopeAndCompanyIdAndStatusNotOrderByOrderIndexAsc(
            IntegrationScope scope, Long companyId, EnvironmentLifecycleStatus status);

    List<IntegrationEnvironment> findByScopeAndUserIdAndStatusNotOrderByOrderIndexAsc(
            IntegrationScope scope, Long userId, EnvironmentLifecycleStatus status);

    List<IntegrationEnvironment> findByScopeAndStatusNotOrderByOrderIndexAsc(
            IntegrationScope scope, EnvironmentLifecycleStatus status);

    Optional<IntegrationEnvironment> findByScopeAndCompanyIdAndEnvKey(
            IntegrationScope scope, Long companyId, String envKey);

    Optional<IntegrationEnvironment> findByScopeAndUserIdAndEnvKey(
            IntegrationScope scope, Long userId, String envKey);

    Optional<IntegrationEnvironment> findByScopeAndEnvKey(
            IntegrationScope scope, String envKey);

    @Query("SELECT e FROM IntegrationEnvironment e WHERE e.status <> 'ARCHIVED' ORDER BY e.orderIndex ASC")
    List<IntegrationEnvironment> findAllNonArchived();

    @Query("SELECT COUNT(e) FROM IntegrationEnvironment e WHERE e.scope = :scope AND (:companyId IS NULL OR e.companyId = :companyId) AND (:userId IS NULL OR e.userId = :userId) AND e.status <> 'ARCHIVED'")
    long countActiveEnvironments(@Param("scope") IntegrationScope scope, @Param("companyId") Long companyId, @Param("userId") Long userId);
}
