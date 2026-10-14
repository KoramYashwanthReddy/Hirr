package com.hyrrapp.modules.integration.repository;

import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationLifecycleState;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationInstanceRepository extends JpaRepository<IntegrationInstance, Long> {

    Optional<IntegrationInstance> findByInstanceKey(String instanceKey);

    List<IntegrationInstance> findByScope(IntegrationScope scope);

    List<IntegrationInstance> findByCompanyId(Long companyId);

    List<IntegrationInstance> findByUserId(Long userId);

    List<IntegrationInstance> findByScopeAndCompanyId(IntegrationScope scope, Long companyId);

    List<IntegrationInstance> findByScopeAndUserId(IntegrationScope scope, Long userId);

    List<IntegrationInstance> findByProviderId(String providerId);

    List<IntegrationInstance> findByCompanyIdAndStatus(Long companyId, IntegrationLifecycleState status);

    List<IntegrationInstance> findByUserIdAndStatus(Long userId, IntegrationLifecycleState status);

    boolean existsByScopeAndCompanyIdAndProviderId(IntegrationScope scope, Long companyId, String providerId);

    boolean existsByScopeAndUserIdAndProviderId(IntegrationScope scope, Long userId, String providerId);

    long countByCompanyId(Long companyId);

    long countByUserId(Long userId);
}
