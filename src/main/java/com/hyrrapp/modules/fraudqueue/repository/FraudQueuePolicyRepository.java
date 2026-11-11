package com.hyrrapp.modules.fraudqueue.repository;

import com.hyrrapp.modules.fraudqueue.entity.FraudQueuePolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudQueuePolicyRepository extends JpaRepository<FraudQueuePolicyEntity, Long> {

    Optional<FraudQueuePolicyEntity> findByPolicyCode(String policyCode);

    List<FraudQueuePolicyEntity> findByActiveTrue();
}

