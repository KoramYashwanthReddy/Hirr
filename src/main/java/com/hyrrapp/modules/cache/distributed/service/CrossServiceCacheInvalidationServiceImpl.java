package com.hyrrapp.modules.cache.distributed.service;

import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.InvalidationFailureTracker;
import com.hyrrapp.modules.cache.distributed.dto.CacheInvalidationEventDto;
import com.hyrrapp.modules.cache.distributed.dto.CacheInvalidationRequest;
import com.hyrrapp.modules.cache.distributed.entity.DistributedCacheInvalidationEventEntity;
import com.hyrrapp.modules.cache.distributed.enums.InvalidationStatus;
import com.hyrrapp.modules.cache.distributed.repository.DistributedCacheInvalidationEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CrossServiceCacheInvalidationServiceImpl implements CrossServiceCacheInvalidationService {

    private final DistributedCacheInvalidationEventRepository invalidationRepository;
    private final CacheService cacheService;
    private final ObjectProvider<InvalidationFailureTracker> failureTrackerProvider;

    // In-memory guard to track highest observed version per resource to suppress out-of-order stale events
    private final ConcurrentHashMap<String, Long> resourceVersionWatermark = new ConcurrentHashMap<>();

    @Override
    @Transactional
    public CacheInvalidationEventDto triggerInvalidation(CacheInvalidationRequest request) {
        if (request == null || request.getNamespace() == null) {
            throw new IllegalArgumentException("Cache invalidation request must specify a valid namespace");
        }

        String invalidationId = "inv-" + UUID.randomUUID().toString().substring(0, 12);
        DistributedCacheInvalidationEventEntity entity = DistributedCacheInvalidationEventEntity.builder()
                .invalidationId(invalidationId)
                .namespace(request.getNamespace())
                .cacheKeyPattern(request.getCacheKeyPattern())
                .tenantId(request.getTenantId())
                .resourceType(request.getResourceType())
                .resourceId(request.getResourceId())
                .resourceVersion(request.getResourceVersion())
                .reason(request.getReason() != null ? request.getReason() : "Administrative Invalidation")
                .status(InvalidationStatus.PENDING)
                .retryCount(0)
                .triggeredBy(request.getTriggeredBy() != null ? request.getTriggeredBy() : "system")
                .correlationId(request.getCorrelationId())
                .createdAt(LocalDateTime.now())
                .build();

        DistributedCacheInvalidationEventEntity saved = invalidationRepository.save(entity);
        CacheInvalidationEventDto eventDto = toDto(saved);

        // Check for active database transaction
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            log.debug("Active PostgreSQL transaction detected. Registering afterCommit cache invalidation hook for [{}]", invalidationId);
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    processInvalidation(eventDto);
                }
            });
        } else {
            // Immediate execution when no transaction is active
            processInvalidation(eventDto);
        }

        return eventDto;
    }

    @Override
    @Transactional
    public void processInvalidation(CacheInvalidationEventDto event) {
        if (event == null || event.getId() == null) return;

        // 1. Monotonic version validation (out-of-order check)
        if (event.getResourceType() != null && event.getResourceId() != null && event.getResourceVersion() != null) {
            String resourceKey = event.getResourceType() + ":" + event.getResourceId();
            Long currentWatermark = resourceVersionWatermark.get(resourceKey);
            if (currentWatermark != null && event.getResourceVersion() < currentWatermark) {
                log.warn("Suppressing out-of-order invalidation for [{}]: event version {} < watermark {}",
                        resourceKey, event.getResourceVersion(), currentWatermark);
                updateEventStatus(event.getId(), InvalidationStatus.SUPPRESSED, "Suppressed out-of-order version " + event.getResourceVersion() + " < " + currentWatermark);
                return;
            }
            resourceVersionWatermark.put(resourceKey, event.getResourceVersion());
        }

        // 2. Perform Redis eviction
        try {
            String pattern = event.getCacheKeyPattern();
            if (pattern.contains("*")) {
                cacheService.deletePattern(pattern);
            } else {
                cacheService.delete(pattern);
            }

            updateEventStatus(event.getId(), InvalidationStatus.COMPLETED, null);
            log.info("Successfully executed distributed cache invalidation [{}]: pattern [{}]", event.getInvalidationId(), pattern);
        } catch (Exception ex) {
            String errMsg = ex.getMessage() != null ? ex.getMessage() : "Redis connection error";
            log.error("Failed to execute cache invalidation [{}]: {}", event.getInvalidationId(), errMsg);

            InvalidationFailureTracker tracker = failureTrackerProvider.getIfAvailable();
            if (tracker != null) {
                tracker.recordFailure("CrossServiceInvalidation:" + event.getCacheKeyPattern(), errMsg);
            }

            updateEventStatus(event.getId(), InvalidationStatus.FAILED, errMsg);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CacheInvalidationEventDto> getFailedInvalidations() {
        return invalidationRepository.findByStatusOrderByCreatedAtDesc(InvalidationStatus.FAILED).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<CacheInvalidationEventDto> getRecentInvalidations() {
        return invalidationRepository.findTop100ByOrderByCreatedAtDesc().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CacheInvalidationEventDto retryInvalidation(Long eventId) {
        DistributedCacheInvalidationEventEntity entity = invalidationRepository.findById(eventId)
                .orElseThrow(() -> new IllegalArgumentException("Invalidation event not found: " + eventId));

        entity.setRetryCount(entity.getRetryCount() + 1);

        try {
            String pattern = entity.getCacheKeyPattern();
            if (pattern.contains("*")) {
                cacheService.deletePattern(pattern);
            } else {
                cacheService.delete(pattern);
            }
            entity.setStatus(InvalidationStatus.COMPLETED);
            entity.setCompletedAt(LocalDateTime.now());
            entity.setErrorMessage(null);
            log.info("Retried invalidation [{}] successfully", entity.getInvalidationId());
        } catch (Exception ex) {
            entity.setStatus(InvalidationStatus.FAILED);
            entity.setErrorMessage("Retry " + entity.getRetryCount() + " failed: " + ex.getMessage());
            log.warn("Retried invalidation [{}] failed: {}", entity.getInvalidationId(), ex.getMessage());
        }

        return toDto(invalidationRepository.save(entity));
    }

    @Override
    @Transactional
    public int retryAllFailed(int maxRetries) {
        List<DistributedCacheInvalidationEventEntity> retryables = invalidationRepository.findRetryableEvents(InvalidationStatus.FAILED, maxRetries);
        int successCount = 0;
        for (DistributedCacheInvalidationEventEntity entity : retryables) {
            entity.setRetryCount(entity.getRetryCount() + 1);
            try {
                String pattern = entity.getCacheKeyPattern();
                if (pattern.contains("*")) {
                    cacheService.deletePattern(pattern);
                } else {
                    cacheService.delete(pattern);
                }
                entity.setStatus(InvalidationStatus.COMPLETED);
                entity.setCompletedAt(LocalDateTime.now());
                entity.setErrorMessage(null);
                successCount++;
            } catch (Exception ex) {
                entity.setStatus(InvalidationStatus.FAILED);
                entity.setErrorMessage("Bulk retry failed: " + ex.getMessage());
            }
            invalidationRepository.save(entity);
        }
        return successCount;
    }

    private void updateEventStatus(Long id, InvalidationStatus status, String errorMessage) {
        try {
            invalidationRepository.findById(id).ifPresent(entity -> {
                entity.setStatus(status);
                entity.setErrorMessage(errorMessage);
                if (status == InvalidationStatus.COMPLETED || status == InvalidationStatus.SUPPRESSED) {
                    entity.setCompletedAt(LocalDateTime.now());
                }
                invalidationRepository.save(entity);
            });
        } catch (Exception ex) {
            log.warn("Could not update invalidation event status: {}", ex.getMessage());
        }
    }

    private CacheInvalidationEventDto toDto(DistributedCacheInvalidationEventEntity e) {
        return CacheInvalidationEventDto.builder()
                .id(e.getId())
                .invalidationId(e.getInvalidationId())
                .namespace(e.getNamespace())
                .cacheKeyPattern(e.getCacheKeyPattern())
                .tenantId(e.getTenantId())
                .resourceType(e.getResourceType())
                .resourceId(e.getResourceId())
                .resourceVersion(e.getResourceVersion())
                .reason(e.getReason())
                .status(e.getStatus())
                .retryCount(e.getRetryCount())
                .errorMessage(e.getErrorMessage())
                .triggeredBy(e.getTriggeredBy())
                .correlationId(e.getCorrelationId())
                .createdAt(e.getCreatedAt())
                .completedAt(e.getCompletedAt())
                .build();
    }
}

