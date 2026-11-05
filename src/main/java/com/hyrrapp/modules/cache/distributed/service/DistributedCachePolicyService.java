package com.hyrrapp.modules.cache.distributed.service;

import com.hyrrapp.modules.cache.distributed.dto.DistributedCachePolicyDto;

import java.util.List;
import java.util.Optional;

public interface DistributedCachePolicyService {

    List<DistributedCachePolicyDto> getAllPolicies();

    Optional<DistributedCachePolicyDto> getPolicy(String namespace);

    DistributedCachePolicyDto savePolicy(DistributedCachePolicyDto dto);

    DistributedCachePolicyDto setPolicyStatus(String namespace, String status);

    void initializeDefaultPoliciesIfEmpty();
}

