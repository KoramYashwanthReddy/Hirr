package com.hyrrapp.modules.cache.distributed.service;

import com.hyrrapp.modules.cache.distributed.dto.DistributedCachePolicyDto;
import com.hyrrapp.modules.cache.distributed.entity.DistributedCachePolicyEntity;
import com.hyrrapp.modules.cache.distributed.repository.DistributedCachePolicyRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DistributedCachePolicyServiceImpl implements DistributedCachePolicyService {

    private final DistributedCachePolicyRepository policyRepository;

    @PostConstruct
    public void init() {
        try {
            initializeDefaultPoliciesIfEmpty();
        } catch (Exception ex) {
            log.warn("Could not auto-initialize distributed cache policies: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<DistributedCachePolicyDto> getAllPolicies() {
        return policyRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DistributedCachePolicyDto> getPolicy(String namespace) {
        if (namespace == null) return Optional.empty();
        return policyRepository.findById(namespace).map(this::toDto);
    }

    @Override
    @Transactional
    public DistributedCachePolicyDto savePolicy(DistributedCachePolicyDto dto) {
        DistributedCachePolicyEntity entity = toEntity(dto);
        entity.setUpdatedAt(LocalDateTime.now());
        DistributedCachePolicyEntity saved = policyRepository.save(entity);
        return toDto(saved);
    }

    @Override
    @Transactional
    public DistributedCachePolicyDto setPolicyStatus(String namespace, String status) {
        DistributedCachePolicyEntity entity = policyRepository.findById(namespace)
                .orElseThrow(() -> new IllegalArgumentException("Cache namespace not found: " + namespace));
        entity.setStatus(status.toUpperCase());
        entity.setUpdatedAt(LocalDateTime.now());
        DistributedCachePolicyEntity saved = policyRepository.save(entity);
        return toDto(saved);
    }

    @Override
    @Transactional
    public void initializeDefaultPoliciesIfEmpty() {
        if (policyRepository.count() > 0) {
            return;
        }

        List<DistributedCachePolicyEntity> defaultPolicies = List.of(
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:recruitment:v1")
                        .serviceName("recruitment-service")
                        .domain("recruitment")
                        .canonicalSource("postgres:jobs,job_applications")
                        .defaultTtlSeconds(300L)
                        .maxTtlSeconds(1800L)
                        .jitterRatio(new BigDecimal("0.15"))
                        .allowNegativeCaching(true)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(true)
                        .evictionEligible(true)
                        .status("ACTIVE")
                        .updatedAt(LocalDateTime.now())
                        .build(),
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:billing:v1")
                        .serviceName("billing-service")
                        .domain("subscriptions")
                        .canonicalSource("postgres:subscription_plans,subscriptions")
                        .defaultTtlSeconds(600L)
                        .maxTtlSeconds(3600L)
                        .jitterRatio(new BigDecimal("0.10"))
                        .allowNegativeCaching(false)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(true)
                        .evictionEligible(true)
                        .status("ACTIVE")
                        .updatedAt(LocalDateTime.now())
                        .build(),
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:recommendation:v1")
                        .serviceName("recommendation-service")
                        .domain("recommendations")
                        .canonicalSource("postgres:recommendation_runs,recommendation_scores")
                        .defaultTtlSeconds(900L)
                        .maxTtlSeconds(7200L)
                        .jitterRatio(new BigDecimal("0.20"))
                        .allowNegativeCaching(true)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(true)
                        .evictionEligible(true)
                        .status("ACTIVE")
                        .updatedAt(LocalDateTime.now())
                        .build(),
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:auth:v1")
                        .serviceName("auth-service")
                        .domain("tokens_and_sessions")
                        .canonicalSource("postgres:users,refresh_tokens")
                        .defaultTtlSeconds(86400L)
                        .maxTtlSeconds(604800L)
                        .jitterRatio(new BigDecimal("0.05"))
                        .allowNegativeCaching(false)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(false)
                        .evictionEligible(true)
                        .status("ACTIVE")
                        .updatedAt(LocalDateTime.now())
                        .build(),
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:search:v1")
                        .serviceName("search-service")
                        .domain("job_search")
                        .canonicalSource("postgres:jobs")
                        .defaultTtlSeconds(180L)
                        .maxTtlSeconds(900L)
                        .jitterRatio(new BigDecimal("0.15"))
                        .allowNegativeCaching(true)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(false)
                        .evictionEligible(true)
                        .status("ACTIVE")
                        .updatedAt(LocalDateTime.now())
                        .build(),
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:notification:v1")
                        .serviceName("notification-service")
                        .domain("preferences")
                        .canonicalSource("postgres:user_notification_preferences")
                        .defaultTtlSeconds(600L)
                        .maxTtlSeconds(3600L)
                        .jitterRatio(new BigDecimal("0.10"))
                        .allowNegativeCaching(false)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(true)
                        .evictionEligible(true)
                        .status("ACTIVE")
                        .updatedAt(LocalDateTime.now())
                        .build(),
                DistributedCachePolicyEntity.builder()
                        .namespace("hirr:company:v1")
                        .serviceName("company-service")
                        .domain("profiles")
                        .canonicalSource("postgres:companies")
                        .defaultTtlSeconds(600L)
                        .maxTtlSeconds(3600L)
                        .jitterRatio(new BigDecimal("0.10"))
                        .allowNegativeCaching(false)
                        .negativeTtlSeconds(60L)
                        .tenantIsolated(true)
                        .evictionEligible(true)
                        .status("ACTIVE")
                        .updatedAt(LocalDateTime.now())
                        .build()
        );

        policyRepository.saveAll(defaultPolicies);
        log.info("Initialized {} default distributed cache policies in PostgreSQL", defaultPolicies.size());
    }

    private DistributedCachePolicyDto toDto(DistributedCachePolicyEntity e) {
        return DistributedCachePolicyDto.builder()
                .namespace(e.getNamespace())
                .serviceName(e.getServiceName())
                .domain(e.getDomain())
                .canonicalSource(e.getCanonicalSource())
                .defaultTtlSeconds(e.getDefaultTtlSeconds())
                .maxTtlSeconds(e.getMaxTtlSeconds())
                .jitterRatio(e.getJitterRatio())
                .allowNegativeCaching(e.getAllowNegativeCaching())
                .negativeTtlSeconds(e.getNegativeTtlSeconds())
                .tenantIsolated(e.getTenantIsolated())
                .evictionEligible(e.getEvictionEligible())
                .status(e.getStatus())
                .updatedAt(e.getUpdatedAt())
                .build();
    }

    private DistributedCachePolicyEntity toEntity(DistributedCachePolicyDto d) {
        return DistributedCachePolicyEntity.builder()
                .namespace(d.getNamespace())
                .serviceName(d.getServiceName())
                .domain(d.getDomain())
                .canonicalSource(d.getCanonicalSource())
                .defaultTtlSeconds(d.getDefaultTtlSeconds())
                .maxTtlSeconds(d.getMaxTtlSeconds())
                .jitterRatio(d.getJitterRatio())
                .allowNegativeCaching(d.getAllowNegativeCaching())
                .negativeTtlSeconds(d.getNegativeTtlSeconds())
                .tenantIsolated(d.getTenantIsolated())
                .evictionEligible(d.getEvictionEligible())
                .status(d.getStatus())
                .updatedAt(d.getUpdatedAt())
                .build();
    }
}

