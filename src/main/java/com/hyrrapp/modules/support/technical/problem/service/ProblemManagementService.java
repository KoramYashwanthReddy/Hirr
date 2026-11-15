package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.*;

import java.util.List;

public interface ProblemManagementService {

    ProblemResponse createProblem(CreateProblemRequest request, UserPrincipal principal);

    ProblemResponse updateProblem(Long problemId, UpdateProblemRequest request, UserPrincipal principal);

    ProblemResponse getProblemById(Long problemId);

    ProblemResponse getProblemByReference(String reference);

    List<ProblemResponse> listProblems(String status, String category, String severity, String search);

    ProblemResponse transitionStatus(Long problemId, TransitionProblemStatusRequest request, UserPrincipal principal);

    ProblemStatsResponse getStats();

    List<ProblemEventResponse> getEvents(Long problemId);

    void logEvent(Long problemId, String eventType, String previousState, String newState, String details, UserPrincipal principal);
}
