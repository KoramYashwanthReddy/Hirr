package com.hyrrapp.modules.cache.distributed.service;

import com.hyrrapp.modules.cache.distributed.enums.CacheWorkloadType;

import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

public interface RedisOutagePolicyCoordinator {

    <T> Optional<T> executeWithOutagePolicy(CacheWorkloadType workloadType,
                                            String resourceIdentifier,
                                            Supplier<Optional<T>> primaryRedisAction,
                                            Supplier<Optional<T>> postgresFallbackAction);

    Map<String, String> getOutagePoliciesSummary();
}

