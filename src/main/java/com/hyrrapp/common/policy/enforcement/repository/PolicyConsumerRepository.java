package com.hyrrapp.common.policy.enforcement.repository;

import com.hyrrapp.common.policy.enforcement.entity.PolicyConsumerEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PolicyConsumerRepository extends JpaRepository<PolicyConsumerEntity, String> {
    Optional<PolicyConsumerEntity> findByServiceNameAndDomainId(String serviceName, String domainId);
    List<PolicyConsumerEntity> findByStatusOrderByDomainIdAsc(String status);
    List<PolicyConsumerEntity> findAllByOrderByDomainIdAscServiceNameAsc();
}
