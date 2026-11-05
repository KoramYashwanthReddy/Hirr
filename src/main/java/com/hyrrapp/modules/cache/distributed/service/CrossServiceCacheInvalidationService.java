package com.hyrrapp.modules.cache.distributed.service;

import com.hyrrapp.modules.cache.distributed.dto.CacheInvalidationEventDto;
import com.hyrrapp.modules.cache.distributed.dto.CacheInvalidationRequest;

import java.util.List;

public interface CrossServiceCacheInvalidationService {

    CacheInvalidationEventDto triggerInvalidation(CacheInvalidationRequest request);

    void processInvalidation(CacheInvalidationEventDto event);

    List<CacheInvalidationEventDto> getFailedInvalidations();

    List<CacheInvalidationEventDto> getRecentInvalidations();

    CacheInvalidationEventDto retryInvalidation(Long eventId);

    int retryAllFailed(int maxRetries);
}

