package com.hyrrapp.modules.integration.repository;

import com.hyrrapp.modules.integration.entity.IntegrationProvider;
import com.hyrrapp.modules.integration.model.IntegrationCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationProviderRepository extends JpaRepository<IntegrationProvider, Long>, JpaSpecificationExecutor<IntegrationProvider> {

    Optional<IntegrationProvider> findByProviderId(String providerId);

    boolean existsByProviderId(String providerId);

    List<IntegrationProvider> findByCategory(IntegrationCategory category);

    List<IntegrationProvider> findByStatus(String status);

    long countByCategoryAndStatusIn(IntegrationCategory category, List<String> statuses);
}
