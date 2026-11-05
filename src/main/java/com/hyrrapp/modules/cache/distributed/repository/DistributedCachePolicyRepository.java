package com.hyrrapp.modules.cache.distributed.repository;

import com.hyrrapp.modules.cache.distributed.entity.DistributedCachePolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DistributedCachePolicyRepository extends JpaRepository<DistributedCachePolicyEntity, String> {

    List<DistributedCachePolicyEntity> findByStatus(String status);

    Optional<DistributedCachePolicyEntity> findByNamespaceAndStatus(String namespace, String status);

    List<DistributedCachePolicyEntity> findByServiceName(String serviceName);
}

