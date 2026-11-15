package com.hyrrapp.modules.support.technical.verification.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.verification.dto.*;

import java.util.List;

public interface TechnicalResolutionService {

    TechnicalResolutionResponse createResolution(CreateTechnicalResolutionRequest request, UserPrincipal principal);

    TechnicalResolutionResponse updateResolution(Long resolutionId, UpdateTechnicalResolutionRequest request, UserPrincipal principal);

    TechnicalResolutionResponse getResolutionById(Long resolutionId);

    TechnicalResolutionResponse getResolutionByReference(String reference);

    List<TechnicalResolutionResponse> listResolutions(String status, String component, String search, UserPrincipal principal);

    List<TechnicalResolutionResponse> getResolutionsForCase(String caseId);

    List<TechnicalResolutionResponse> getResolutionsForProblem(Long problemId);

    TechnicalResolutionResponse transitionStatus(Long resolutionId, TransitionResolutionStatusRequest request, UserPrincipal principal);

    ResolutionStatsResponse getStats(UserPrincipal principal);

    List<ResolutionEventResponse> getEvents(Long resolutionId);

    void logEvent(Long resolutionId, String eventType, String previousState, String newState, String description, UserPrincipal principal);
}

