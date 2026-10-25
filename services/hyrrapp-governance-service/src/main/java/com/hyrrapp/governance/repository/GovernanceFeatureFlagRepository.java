package com.hyrrapp.governance.repository;

import com.hyrrapp.governance.model.GovernanceFeatureFlag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GovernanceFeatureFlagRepository extends JpaRepository<GovernanceFeatureFlag, Long>, JpaSpecificationExecutor<GovernanceFeatureFlag> {

    Optional<GovernanceFeatureFlag> findByFlagKey(String flagKey);

    boolean existsByFlagKey(String flagKey);

    List<GovernanceFeatureFlag> findByStatus(String status);

    List<GovernanceFeatureFlag> findAllByEnvironment(String environment);

    Page<GovernanceFeatureFlag> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
