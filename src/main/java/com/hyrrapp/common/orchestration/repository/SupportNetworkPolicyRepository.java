package com.hyrrapp.common.orchestration.repository;

import com.hyrrapp.common.orchestration.entity.SupportNetworkPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportNetworkPolicyRepository extends JpaRepository<SupportNetworkPolicyEntity, Long> {
    Optional<SupportNetworkPolicyEntity> findByPolicyId(String policyId);
    boolean existsByPolicyId(String policyId);
    List<SupportNetworkPolicyEntity> findByTargetServiceId(String targetServiceId);
    List<SupportNetworkPolicyEntity> findByStatus(String status);
}

