package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.RolloutStatus;
import com.hyrrapp.modules.featureflag.entity.RolloutUnit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface RolloutService {

    RolloutResponse createRollout(CreateRolloutRequest request, Long actorId, String actorEmail);

    Page<RolloutResponse> getRollouts(
            Long featureId,
            Long environmentId,
            RolloutStatus status,
            RolloutUnit rolloutUnit,
            String search,
            Pageable pageable
    );

    RolloutResponse getRolloutById(Long rolloutId);

    RolloutResponse updateRollout(Long rolloutId, UpdateRolloutRequest request, Long actorId, String actorEmail);

    RolloutResponse activateRollout(Long rolloutId, Long actorId, String actorEmail);

    RolloutResponse pauseRollout(Long rolloutId, Long actorId, String actorEmail);

    RolloutResponse resumeRollout(Long rolloutId, Long actorId, String actorEmail);

    RolloutResponse stopRollout(Long rolloutId, Long actorId, String actorEmail);

    RolloutResponse archiveRollout(Long rolloutId, Long actorId, String actorEmail);

    RolloutStatsResponse getRolloutStats();

    RolloutPreviewResponse previewRollout(Long rolloutId, RolloutPreviewRequest previewRequest);
}
