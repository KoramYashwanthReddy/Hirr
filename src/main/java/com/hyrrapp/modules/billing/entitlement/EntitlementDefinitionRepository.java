package com.hyrrapp.modules.billing.entitlement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EntitlementDefinitionRepository extends JpaRepository<EntitlementDefinitionEntity, Long> {

    Optional<EntitlementDefinitionEntity> findByFeatureCode(String featureCode);

    List<EntitlementDefinitionEntity> findByIsActiveTrueOrderByCategoryAscFeatureNameAsc();

    List<EntitlementDefinitionEntity> findByCategory(EntitlementCategory category);

    boolean existsByFeatureCode(String featureCode);
}
