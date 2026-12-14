package com.hyrrapp.modules.velocity.service.impl;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ServiceUnavailableException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.velocity.dto.*;
import com.hyrrapp.modules.velocity.entity.ReferralVelocityEnforcementEntity;
import com.hyrrapp.modules.velocity.entity.ReferralVelocityEventEntity;
import com.hyrrapp.modules.velocity.entity.ReferralVelocityPolicyEntity;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementAction;
import com.hyrrapp.modules.velocity.model.VelocityEnforcementMode;
import com.hyrrapp.modules.velocity.model.VelocityPolicyScope;
import com.hyrrapp.modules.velocity.repository.ReferralVelocityEnforcementRepository;
import com.hyrrapp.modules.velocity.repository.ReferralVelocityEventRepository;
import com.hyrrapp.modules.velocity.repository.ReferralVelocityPolicyRepository;
import com.hyrrapp.modules.velocity.service.ReferralVelocityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralVelocityServiceImpl implements ReferralVelocityService {

    private final ReferralVelocityPolicyRepository policyRepository;
    private final ReferralVelocityEventRepository eventRepository;
    private final ReferralVelocityEnforcementRepository enforcementRepository;
    private final ObjectProvider<CacheService> cacheServiceProvider;

    public static final int MAX_FALLBACK_BUCKETS = 20_000;
    private final ConcurrentHashMap<String, InMemoryBucket> localBuckets = new ConcurrentHashMap<>();

    static class InMemoryBucket {
        final AtomicInteger count = new AtomicInteger(0);
        volatile long windowStartEpochSecond = Instant.now().getEpochSecond();
        volatile long lastAccessedEpochSecond = Instant.now().getEpochSecond();

        synchronized int increment(int windowSeconds) {
            long currentSecond = Instant.now().getEpochSecond();
            this.lastAccessedEpochSecond = currentSecond;
            if (currentSecond - windowStartEpochSecond >= windowSeconds) {
                count.set(0);
                windowStartEpochSecond = currentSecond;
            }
            return count.incrementAndGet();
        }

        synchronized int currentCount(int windowSeconds) {
            return Instant.now().getEpochSecond() - windowStartEpochSecond >= windowSeconds ? 0 : count.get();
        }

        long getRemainingSeconds(int windowSeconds) {
            long currentSecond = Instant.now().getEpochSecond();
            long elapsed = currentSecond - windowStartEpochSecond;
            return Math.max(1, windowSeconds - elapsed);
        }

        boolean isStale(long currentSecond) {
            return (currentSecond - lastAccessedEpochSecond) > 300L;
        }
    }

    @Scheduled(fixedDelay = 60_000)
    public void evictStaleBuckets() {
        long now = Instant.now().getEpochSecond();
        localBuckets.entrySet().removeIf(entry -> entry.getValue().isStale(now));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public VelocityDecisionDto checkVelocity(VelocityCheckRequest request) {
        return evaluateVelocity(request, false);
    }

    @Override
    @Transactional(readOnly = true)
    public VelocityDecisionDto checkSelfVelocity(VelocityCheckRequest request) {
        return evaluateVelocity(request, true);
    }

    private VelocityDecisionDto evaluateVelocity(VelocityCheckRequest request, boolean selfCheck) {
        if (request == null || request.getActivityType() == null) {
            throw new BadRequestException("Velocity activity type is required");
        }

        VelocityActivityType activityType = request.getActivityType();
        String actorId = (request.getActorId() != null && !request.getActorId().isBlank())
                ? request.getActorId().trim()
                : (request.getClientIp() != null && !request.getClientIp().isBlank() ? request.getClientIp().trim() : "anonymous");
        Long companyId = request.getCompanyId();

        // 1. Check if actor is currently subjected to an active temporary block
        Optional<ReferralVelocityEnforcementEntity> activeEnforcement = enforcementRepository
                .findFirstByActorIdAndCompanyIdAndActivityTypeAndActiveTrueAndBlockedUntilAfter(
                        actorId, companyId, activityType, LocalDateTime.now()
                );

        if (activeEnforcement.isPresent()) {
            ReferralVelocityEnforcementEntity enf = activeEnforcement.get();
            long remainingBlockSeconds = Math.max(1, Duration.between(LocalDateTime.now(), enf.getBlockedUntil()).toSeconds());
            log.warn("Referral velocity check blocked by active enforcement {}", enf.getEnforcementReference());

            return VelocityDecisionDto.builder()
                    .allowed(false)
                    .action(VelocityEnforcementAction.TEMPORARILY_BLOCK)
                    .activityType(activityType)
                    .observedCount(1)
                    .maxLimit(0)
                    .windowSeconds((int) remainingBlockSeconds)
                    .retryAfterSeconds(remainingBlockSeconds)
                    .blockedUntil(enf.getBlockedUntil())
                    .reason("Actor is temporarily blocked due to previous velocity violations. Active until " + enf.getBlockedUntil())
                    .build();
        }

        // 2. Query policies matching activity and company
        List<ReferralVelocityPolicyEntity> policies = policyRepository.findActivePoliciesForActivityAndCompany(activityType, companyId);
        if (policies.isEmpty()) {
            policies = getDefaultFallbackPolicies(activityType, companyId);
        }

        // Client self-checks must not consume counters shared with other users.
        if (selfCheck) {
            policies = new ArrayList<>(policies.stream()
                    .filter(policy -> policy.getScope() == VelocityPolicyScope.PER_ACCOUNT)
                    .toList());
        }

        if (policies.isEmpty()) {
            VelocityDecisionDto decision = VelocityDecisionDto.defaultAllow(activityType);
            if (selfCheck) {
                decision.setReason("No account policy applies; shared policies are checked during the operation");
            }
            return decision;
        }

        // 3. Sort by scope precedence: PER_ACCOUNT (1) > PER_LINK (2) > PER_CAMPAIGN (3) > PER_COMPANY (4) > GLOBAL (5)
        policies.sort(Comparator.comparingInt(p -> p.getScope().getPrecedence()));

        // 4. Evaluate each policy
        for (ReferralVelocityPolicyEntity policy : policies) {
            if (policy.getEnforcementMode() == VelocityEnforcementMode.DISABLED) {
                continue;
            }

            String rateKey = buildRateLimitKey(policy, actorId, companyId, request.getResourceId());
            int observedCount = selfCheck ? peekCounter(rateKey, policy.getWindowSeconds()) + 1
                    : incrementCounter(rateKey, policy.getWindowSeconds());
            long retryAfterSeconds = calculateRetryAfterSeconds(rateKey, policy.getWindowSeconds());

            if (observedCount > policy.getMaxOperations()) {
                log.warn("Velocity threshold exceeded: policy={}, activity={}, observed={}, max={}, mode={}",
                        policy.getPolicyCode(), activityType, observedCount, policy.getMaxOperations(), policy.getEnforcementMode());

                if (policy.getEnforcementMode() == VelocityEnforcementMode.MONITOR_ONLY) {
                    if (!selfCheck) {
                        recordEvent(policy, actorId, companyId, request.getResourceId(), rateKey, observedCount,
                                VelocityEnforcementAction.ALLOW, null,
                                "[MONITOR_ONLY] Threshold exceeded (" + observedCount + "/" + policy.getMaxOperations() + ")");
                    }
                    continue;
                }

                // Policy mode is ENFORCE
                VelocityEnforcementAction action = policy.getAction() != null ? policy.getAction() : VelocityEnforcementAction.THROTTLE;
                LocalDateTime blockedUntil = null;

                if (action == VelocityEnforcementAction.TEMPORARILY_BLOCK && !selfCheck) {
                    int blockDuration = policy.getBlockDurationSeconds() != null && policy.getBlockDurationSeconds() > 0
                            ? policy.getBlockDurationSeconds()
                            : 1800;
                    blockedUntil = LocalDateTime.now().plusSeconds(blockDuration);

                    ReferralVelocityEnforcementEntity enforcement = ReferralVelocityEnforcementEntity.builder()
                            .enforcementReference("ENF-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                            .companyId(companyId)
                            .activityType(activityType)
                            .actorId(actorId)
                            .resourceId(request.getResourceId())
                            .rateLimitKey(rateKey)
                            .action(VelocityEnforcementAction.TEMPORARILY_BLOCK)
                            .blockedAt(LocalDateTime.now())
                            .blockedUntil(blockedUntil)
                            .active(true)
                            .notes("Automated temporary block triggered by policy " + policy.getPolicyCode() + " (" + observedCount + "/" + policy.getMaxOperations() + " in " + policy.getWindowSeconds() + "s)")
                            .build();

                    enforcementRepository.save(enforcement);
                    retryAfterSeconds = blockDuration;
                }

                if (!selfCheck) {
                    recordEvent(policy, actorId, companyId, request.getResourceId(), rateKey, observedCount, action,
                            blockedUntil, "Rate limit exceeded (" + observedCount + "/" + policy.getMaxOperations() + " in " + policy.getWindowSeconds() + "s). Action: " + action);
                }

                boolean isAllowed = (action == VelocityEnforcementAction.REFER_FOR_RISK_ASSESSMENT || action == VelocityEnforcementAction.ALLOW_AND_RECORD);

                return VelocityDecisionDto.builder()
                        .allowed(isAllowed)
                        .action(action)
                        .policyCode(policy.getPolicyCode())
                        .activityType(activityType)
                        .observedCount(observedCount)
                        .maxLimit(policy.getMaxOperations())
                        .windowSeconds(policy.getWindowSeconds())
                        .retryAfterSeconds(retryAfterSeconds)
                        .blockedUntil(blockedUntil)
                        .reason("Operation exceeded velocity limit under policy " + policy.getPolicyCode() + ". Action taken: " + action)
                        .build();
            }
        }

        // All active policies satisfied
        ReferralVelocityPolicyEntity primaryPolicy = policies.get(0);
        VelocityDecisionDto decision = VelocityDecisionDto.allow(
                activityType,
                1,
                primaryPolicy.getMaxOperations(),
                primaryPolicy.getWindowSeconds()
        );
        if (selfCheck) {
            decision.setReason("Account policy allows this self-check; shared policies are checked during the operation");
        }
        return decision;
    }

    private String buildRateLimitKey(ReferralVelocityPolicyEntity policy, String actorId, Long companyId, String resourceId) {
        String base = "ref:vel:" + policy.getActivityType().name().toLowerCase()
                + ":co:" + (companyId == null ? "global" : companyId)
                + ":policy:" + policy.getPolicyCode();
        String material = switch (policy.getScope()) {
            case PER_ACCOUNT -> base + ":act:" + (actorId != null ? actorId : "anonymous");
            case PER_LINK -> base + ":link:" + (resourceId != null ? resourceId : "all");
            case PER_CAMPAIGN -> base + ":camp:" + (resourceId != null ? resourceId : "all");
            case PER_COMPANY -> base;
            case GLOBAL -> base + ":global";
        };
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8));
            return "ref:vel:v2:" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Required SHA-256 digest is unavailable", ex);
        }
    }

    private int incrementCounter(String rateKey, int windowSeconds) {
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null && cacheService.isAvailable()) {
            try {
                Long val = cacheService.increment(rateKey, 1, windowSeconds);
                if (val != null && val >= 0) {
                    return val > Integer.MAX_VALUE ? Integer.MAX_VALUE : val.intValue();
                }
            } catch (Exception ex) {
                log.error("Referral velocity counter unavailable", ex);
            }
            throw new ServiceUnavailableException("Referral velocity counter is unavailable");
        }
        if (cacheService != null) {
            throw new ServiceUnavailableException("Referral velocity counter is unavailable");
        }

        // In-memory bounded fallback
        if (localBuckets.size() >= MAX_FALLBACK_BUCKETS) {
            evictStaleBuckets();
            if (localBuckets.size() >= MAX_FALLBACK_BUCKETS && !localBuckets.containsKey(rateKey)) {
                throw new ServiceUnavailableException("Referral velocity counter capacity exceeded");
            }
        }
        InMemoryBucket bucket = localBuckets.computeIfAbsent(rateKey, k -> new InMemoryBucket());
        return bucket.increment(windowSeconds);
    }

    private int peekCounter(String rateKey, int windowSeconds) {
        CacheService cacheService = cacheServiceProvider.getIfAvailable();
        if (cacheService != null) {
            if (!cacheService.isAvailable()) {
                throw new ServiceUnavailableException("Referral velocity counter is unavailable");
            }
            try {
                String value = cacheService.getString(rateKey).orElse("0");
                long observed = Long.parseLong(value);
                return (int) Math.min(Integer.MAX_VALUE - 1L, Math.max(0L, observed));
            } catch (NumberFormatException ex) {
                throw new ServiceUnavailableException("Referral velocity counter is invalid", ex);
            }
        }
        InMemoryBucket bucket = localBuckets.get(rateKey);
        return bucket == null ? 0 : bucket.currentCount(windowSeconds);
    }

    private long calculateRetryAfterSeconds(String rateKey, int windowSeconds) {
        InMemoryBucket bucket = localBuckets.get(rateKey);
        if (bucket != null) {
            return bucket.getRemainingSeconds(windowSeconds);
        }
        return windowSeconds;
    }

    private void recordEvent(
            ReferralVelocityPolicyEntity policy,
            String actorId,
            Long companyId,
            String resourceId,
            String rateLimitKey,
            int observedCount,
            VelocityEnforcementAction action,
            LocalDateTime blockedUntil,
            String reason
    ) {
        ReferralVelocityEventEntity event = ReferralVelocityEventEntity.builder()
                    .eventReference("VLE-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                    .companyId(companyId)
                    .activityType(policy.getActivityType())
                    .scope(policy.getScope())
                    .actorId(actorId)
                    .resourceId(resourceId)
                    .rateLimitKey(rateLimitKey)
                    .observedCount(observedCount)
                    .maxLimit(policy.getMaxOperations())
                    .windowSeconds(policy.getWindowSeconds())
                    .actionTaken(action)
                    .blockedUntil(blockedUntil)
                    .decisionReason(reason)
                    .createdAt(LocalDateTime.now())
                    .build();

        eventRepository.save(event);
    }

    private List<ReferralVelocityPolicyEntity> getDefaultFallbackPolicies(VelocityActivityType activityType, Long companyId) {
        List<ReferralVelocityPolicyEntity> defaults = new ArrayList<>();
        switch (activityType) {
            case REFERRAL_LINK_CREATE -> {
                defaults.add(ReferralVelocityPolicyEntity.builder()
                        .policyCode("DEFAULT_LINK_CREATE_BURST")
                        .policyName("Default Link Creation Burst Limit")
                        .activityType(activityType)
                        .scope(VelocityPolicyScope.PER_ACCOUNT)
                        .maxOperations(10)
                        .windowSeconds(60)
                        .action(VelocityEnforcementAction.THROTTLE)
                        .enforcementMode(VelocityEnforcementMode.ENFORCE)
                        .active(true)
                        .build());
            }
            case REFERRAL_CLAIM_CREATE -> {
                defaults.add(ReferralVelocityPolicyEntity.builder()
                        .policyCode("DEFAULT_CLAIM_BURST")
                        .policyName("Default Claim Creation Burst Limit")
                        .activityType(activityType)
                        .scope(VelocityPolicyScope.PER_ACCOUNT)
                        .maxOperations(5)
                        .windowSeconds(60)
                        .action(VelocityEnforcementAction.THROTTLE)
                        .enforcementMode(VelocityEnforcementMode.ENFORCE)
                        .active(true)
                        .build());
            }
            case REFERRAL_SUBMISSION -> {
                defaults.add(ReferralVelocityPolicyEntity.builder()
                        .policyCode("DEFAULT_SUBMISSION_BURST")
                        .policyName("Default Submission Burst Limit")
                        .activityType(activityType)
                        .scope(VelocityPolicyScope.PER_ACCOUNT)
                        .maxOperations(10)
                        .windowSeconds(300)
                        .action(VelocityEnforcementAction.THROTTLE)
                        .enforcementMode(VelocityEnforcementMode.ENFORCE)
                        .active(true)
                        .build());
            }
            case REFERRAL_TOKEN_INVALID_ATTEMPT -> {
                defaults.add(ReferralVelocityPolicyEntity.builder()
                        .policyCode("DEFAULT_TOKEN_INVALID_BLOCK")
                        .policyName("Default Invalid Token Brute Force Guard")
                        .activityType(activityType)
                        .scope(VelocityPolicyScope.PER_ACCOUNT)
                        .maxOperations(5)
                        .windowSeconds(60)
                        .action(VelocityEnforcementAction.TEMPORARILY_BLOCK)
                        .blockDurationSeconds(1800)
                        .enforcementMode(VelocityEnforcementMode.ENFORCE)
                        .active(true)
                        .build());
            }
            case REFERRAL_OPERATION_FAILURE -> {
                defaults.add(ReferralVelocityPolicyEntity.builder()
                        .policyCode("DEFAULT_OPERATION_FAILURE_SPIKE")
                        .policyName("Default Operation Failure Spike Limit")
                        .activityType(activityType)
                        .scope(VelocityPolicyScope.PER_ACCOUNT)
                        .maxOperations(15)
                        .windowSeconds(300)
                        .action(VelocityEnforcementAction.REFER_FOR_RISK_ASSESSMENT)
                        .enforcementMode(VelocityEnforcementMode.ENFORCE)
                        .active(true)
                        .build());
            }
            case CAMPAIGN_CREATE -> {
                defaults.add(ReferralVelocityPolicyEntity.builder()
                        .policyCode("DEFAULT_CAMPAIGN_CREATE_BURST")
                        .policyName("Default Campaign Create Burst Limit")
                        .activityType(activityType)
                        .scope(VelocityPolicyScope.PER_COMPANY)
                        .companyId(companyId)
                        .maxOperations(5)
                        .windowSeconds(60)
                        .action(VelocityEnforcementAction.THROTTLE)
                        .enforcementMode(VelocityEnforcementMode.ENFORCE)
                        .active(true)
                        .build());
            }
            default -> {
                defaults.add(ReferralVelocityPolicyEntity.builder()
                        .policyCode("DEFAULT_GENERIC_VELOCITY")
                        .policyName("Default Generic Velocity Limit")
                        .activityType(activityType)
                        .scope(VelocityPolicyScope.PER_ACCOUNT)
                        .maxOperations(20)
                        .windowSeconds(60)
                        .action(VelocityEnforcementAction.THROTTLE)
                        .enforcementMode(VelocityEnforcementMode.ENFORCE)
                        .active(true)
                        .build());
            }
        }
        return defaults;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralVelocityPolicyDto> getPolicies(Long companyId, VelocityActivityType activityType, Pageable pageable) {
        return policyRepository.searchPolicies(companyId, activityType, pageable)
                .map(this::toPolicyDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralVelocityPolicyDto getPolicyById(Long id) {
        ReferralVelocityPolicyEntity entity = policyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Velocity policy not found with ID: " + id));
        return toPolicyDto(entity);
    }

    @Override
    @Transactional
    public ReferralVelocityPolicyDto createPolicy(CreateVelocityPolicyRequest request) {
        if (request == null || request.getPolicyCode() == null || request.getPolicyCode().isBlank()
                || request.getPolicyName() == null || request.getPolicyName().isBlank()
                || request.getActivityType() == null || request.getScope() == null
                || request.getMaxOperations() == null || request.getMaxOperations() < 1 || request.getMaxOperations() > 100000
                || request.getWindowSeconds() == null || request.getWindowSeconds() < 1 || request.getWindowSeconds() > 86400) {
            throw new BadRequestException("Invalid referral velocity policy configuration");
        }
        String policyCode = request.getPolicyCode().trim().toUpperCase(Locale.ROOT);
        if (policyRepository.findByPolicyCode(policyCode).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Referral velocity policy code already exists");
        }

        ReferralVelocityPolicyEntity entity = ReferralVelocityPolicyEntity.builder()
                .policyCode(policyCode)
                .policyName(request.getPolicyName().trim())
                .description(request.getDescription())
                .activityType(request.getActivityType())
                .scope(request.getScope())
                .companyId(request.getCompanyId())
                .maxOperations(request.getMaxOperations())
                .windowSeconds(request.getWindowSeconds())
                .action(request.getAction() != null ? request.getAction() : VelocityEnforcementAction.THROTTLE)
                .blockDurationSeconds(request.getBlockDurationSeconds() != null ? request.getBlockDurationSeconds() : 0)
                .enforcementMode(request.getEnforcementMode() != null ? request.getEnforcementMode() : VelocityEnforcementMode.ENFORCE)
                .active(true)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        ReferralVelocityPolicyEntity saved = policyRepository.save(entity);
        return toPolicyDto(saved);
    }

    @Override
    @Transactional
    public ReferralVelocityPolicyDto updatePolicy(Long id, UpdateVelocityPolicyRequest request) {
        ReferralVelocityPolicyEntity entity = policyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Velocity policy not found with ID: " + id));

        if (request.getPolicyName() != null && !request.getPolicyName().isBlank()) {
            entity.setPolicyName(request.getPolicyName().trim());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription().trim());
        }
        if (request.getMaxOperations() != null) {
            entity.setMaxOperations(request.getMaxOperations());
        }
        if (request.getWindowSeconds() != null) {
            entity.setWindowSeconds(request.getWindowSeconds());
        }
        if (request.getAction() != null) {
            entity.setAction(request.getAction());
        }
        if (request.getBlockDurationSeconds() != null) {
            entity.setBlockDurationSeconds(request.getBlockDurationSeconds());
        }
        if (request.getEnforcementMode() != null) {
            entity.setEnforcementMode(request.getEnforcementMode());
        }
        if (request.getActive() != null) {
            entity.setActive(request.getActive());
        }
        entity.setUpdatedAt(LocalDateTime.now());

        return toPolicyDto(policyRepository.save(entity));
    }

    @Override
    @Transactional
    public ReferralVelocityPolicyDto togglePolicyStatus(Long id, boolean active) {
        ReferralVelocityPolicyEntity entity = policyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Velocity policy not found with ID: " + id));
        entity.setActive(active);
        entity.setUpdatedAt(LocalDateTime.now());
        return toPolicyDto(policyRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralVelocityMetricsDto getMetrics(Long companyId) {
        long totalEvents = companyId == null ? eventRepository.count() : eventRepository.countByCompanyId(companyId);
        long throttledEvents = countByAction(companyId, VelocityEnforcementAction.THROTTLE);
        long blockedEvents = countByAction(companyId, VelocityEnforcementAction.TEMPORARILY_BLOCK);
        long riskReferred = countByAction(companyId, VelocityEnforcementAction.REFER_FOR_RISK_ASSESSMENT);
        long activeEnforcements = companyId == null ? enforcementRepository.countByActiveTrue()
                : enforcementRepository.countByCompanyIdAndActiveTrue(companyId);

        Map<String, Long> eventsByActivity = new HashMap<>();
        for (VelocityActivityType type : VelocityActivityType.values()) {
            long count = companyId == null ? eventRepository.countByActivityType(type)
                    : eventRepository.countByCompanyIdAndActivityType(companyId, type);
            eventsByActivity.put(type.name(), count);
        }

        return ReferralVelocityMetricsDto.builder()
                .totalEvents(totalEvents)
                .throttledEvents(throttledEvents)
                .blockedEvents(blockedEvents)
                .riskReferredEvents(riskReferred)
                .activeEnforcements(activeEnforcements)
                .eventsByActivity(eventsByActivity)
                .build();
    }

    private long countByAction(Long companyId, VelocityEnforcementAction action) {
        return companyId == null ? eventRepository.countByActionTaken(action)
                : eventRepository.countByCompanyIdAndActionTaken(companyId, action);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralVelocityEventDto> getEvents(
            Long companyId,
            VelocityActivityType activityType,
            VelocityEnforcementAction action,
            String actorId,
            Pageable pageable
    ) {
        return eventRepository.searchEvents(companyId, activityType, action, actorId, pageable)
                .map(event -> new ReferralVelocityEventDto(
                        event.getId(), event.getEventReference(), event.getCompanyId(), event.getActivityType(),
                        event.getScope(), event.getActorId(), event.getResourceId(), event.getRateLimitKey(),
                        event.getObservedCount(), event.getMaxLimit(), event.getWindowSeconds(),
                        event.getActionTaken(), event.getBlockedUntil(), event.getDecisionReason(), event.getCreatedAt()));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralVelocityEnforcementDto> getEnforcements(
            Long companyId,
            Boolean active,
            VelocityActivityType activityType,
            String actorId,
            Pageable pageable
    ) {
        return enforcementRepository.searchEnforcements(companyId, active, activityType, actorId, pageable)
                .map(this::toEnforcementDto);
    }

    @Override
    @Transactional
    public ReferralVelocityEnforcementDto releaseEnforcement(Long id, String releasedBy, ReleaseEnforcementRequest request) {
        ReferralVelocityEnforcementEntity enforcement = enforcementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Enforcement record not found with ID: " + id));

        if (Boolean.FALSE.equals(enforcement.getActive())) {
            return toEnforcementDto(enforcement);
        }

        enforcement.setActive(false);
        enforcement.setReleasedAt(LocalDateTime.now());
        enforcement.setReleasedBy(releasedBy != null ? releasedBy : "ADMIN");
        enforcement.setReleaseReason(request != null && request.getReason() != null ? request.getReason() : "Manual release by administrator");
        if (request != null && request.getNotes() != null) {
            enforcement.setNotes(request.getNotes());
        }

        return toEnforcementDto(enforcementRepository.save(enforcement));
    }

    private ReferralVelocityPolicyDto toPolicyDto(ReferralVelocityPolicyEntity entity) {
        return ReferralVelocityPolicyDto.builder()
                .id(entity.getId())
                .policyCode(entity.getPolicyCode())
                .policyName(entity.getPolicyName())
                .description(entity.getDescription())
                .activityType(entity.getActivityType())
                .scope(entity.getScope())
                .companyId(entity.getCompanyId())
                .maxOperations(entity.getMaxOperations())
                .windowSeconds(entity.getWindowSeconds())
                .action(entity.getAction())
                .blockDurationSeconds(entity.getBlockDurationSeconds())
                .enforcementMode(entity.getEnforcementMode())
                .active(entity.getActive())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReferralVelocityEnforcementDto toEnforcementDto(ReferralVelocityEnforcementEntity entity) {
        return ReferralVelocityEnforcementDto.builder()
                .id(entity.getId())
                .enforcementReference(entity.getEnforcementReference())
                .companyId(entity.getCompanyId())
                .activityType(entity.getActivityType())
                .actorId(entity.getActorId())
                .resourceId(entity.getResourceId())
                .rateLimitKey(entity.getRateLimitKey())
                .action(entity.getAction())
                .blockedAt(entity.getBlockedAt())
                .blockedUntil(entity.getBlockedUntil())
                .active(entity.getActive())
                .releasedAt(entity.getReleasedAt())
                .releasedBy(entity.getReleasedBy())
                .releaseReason(entity.getReleaseReason())
                .notes(entity.getNotes())
                .build();
    }
}

