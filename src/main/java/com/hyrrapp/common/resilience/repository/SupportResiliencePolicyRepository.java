package com.hyrrapp.common.resilience.repository;

import com.hyrrapp.common.resilience.entity.SupportResiliencePolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportResiliencePolicyRepository extends JpaRepository<SupportResiliencePolicyEntity, Long> {

    Optional<SupportResiliencePolicyEntity> findByPolicyId(String policyId);

    Optional<SupportResiliencePolicyEntity> findByDependencyId(String dependencyId);

    List<SupportResiliencePolicyEntity> findByEnabledTrue();
}

