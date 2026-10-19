package com.hyrrapp.modules.billing.risk;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RiskPolicyRepository extends JpaRepository<RiskPolicyEntity, Long> {

    Optional<RiskPolicyEntity> findByPolicyId(String policyId);

    Optional<RiskPolicyEntity> findFirstByStatusAndEnabledTrueOrderByVersionDesc(RiskPolicyStatus status);

    List<RiskPolicyEntity> findAllByOrderByCreatedAtDesc();

    boolean existsByPolicyId(String policyId);
}
