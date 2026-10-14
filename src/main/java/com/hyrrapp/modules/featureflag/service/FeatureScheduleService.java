package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.ScheduleOperationType;
import com.hyrrapp.modules.featureflag.entity.ScheduleStatus;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface FeatureScheduleService {

    FeatureScheduleResponse createSchedule(CreateFeatureScheduleRequest request, Long actorId, String actorEmail);

    FeatureScheduleResponse updateSchedule(Long scheduleId, UpdateFeatureScheduleRequest request, Long actorId, String actorEmail);

    FeatureScheduleResponse getScheduleById(Long scheduleId);

    PageResponse<FeatureScheduleResponse> getSchedules(
            Long featureFlagId,
            Long environmentId,
            ScheduleStatus status,
            ScheduleOperationType operationType,
            String search,
            Pageable pageable
    );

    FeatureScheduleResponse cancelSchedule(Long scheduleId, Long actorId, String actorEmail);

    FeatureScheduleResponse retrySchedule(Long scheduleId, Long actorId, String actorEmail);

    List<FeatureScheduleHistoryResponse> getScheduleHistory(Long scheduleId);

    FeatureScheduleStatsResponse getScheduleStats();
}
