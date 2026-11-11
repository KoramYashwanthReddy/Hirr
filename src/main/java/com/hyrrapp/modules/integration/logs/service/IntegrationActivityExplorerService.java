package com.hyrrapp.modules.integration.logs.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.logs.dto.*;
import com.hyrrapp.modules.integration.logs.model.ActivityCategory;
import com.hyrrapp.modules.integration.logs.model.ActivityOutcome;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface IntegrationActivityExplorerService {

    Page<UnifiedActivityItemDto> searchActivities(
            UserPrincipal principal,
            LocalDateTime from,
            LocalDateTime to,
            ActivityCategory category,
            ActivityOutcome outcome,
            String eventId,
            String query,
            Pageable pageable
    );

    UnifiedActivityDetailResponse getActivityDetail(UserPrincipal principal, String activityId);

    IntegrationTraceGraphResponse getTraceGraph(UserPrincipal principal, String eventId);

    ActivityFilterOptionsDto getFilterOptions(UserPrincipal principal);

    byte[] exportCsv(
            UserPrincipal principal,
            LocalDateTime from,
            LocalDateTime to,
            ActivityCategory category,
            ActivityOutcome outcome,
            String eventId,
            String query
    );
}
