package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.PolicyConsumerAckEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PolicyConsumerAckRepository extends JpaRepository<PolicyConsumerAckEntity, Long> {
    List<PolicyConsumerAckEntity> findByConsumerIdOrderByAcknowledgedAtDescIdDesc(String consumerId);
    List<PolicyConsumerAckEntity> findTop50ByOrderByAcknowledgedAtDescIdDesc();
}
