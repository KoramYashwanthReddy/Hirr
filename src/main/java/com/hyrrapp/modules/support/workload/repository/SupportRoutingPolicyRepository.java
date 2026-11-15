package com.hyrrapp.modules.support.workload.repository;

import com.hyrrapp.modules.support.workload.entity.SupportRoutingPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRoutingPolicyRepository extends JpaRepository<SupportRoutingPolicyEntity, Long> {

    Optional<SupportRoutingPolicyEntity> findByPolicyId(String policyId);

    List<SupportRoutingPolicyEntity> findByActiveTrue();

    List<SupportRoutingPolicyEntity> findByDepartmentIdAndActiveTrue(String departmentId);

    List<SupportRoutingPolicyEntity> findByQueueIdAndActiveTrue(String queueId);

    Optional<SupportRoutingPolicyEntity> findFirstByQueueIdAndActiveTrue(String queueId);

    Optional<SupportRoutingPolicyEntity> findFirstByDepartmentIdAndActiveTrue(String departmentId);
}

