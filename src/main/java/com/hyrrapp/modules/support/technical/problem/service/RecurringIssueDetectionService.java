package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.ConvertDetectionRequest;
import com.hyrrapp.modules.support.technical.problem.dto.DetectionCandidateResponse;
import com.hyrrapp.modules.support.technical.problem.dto.ProblemResponse;
import com.hyrrapp.modules.support.technical.problem.dto.ReviewDetectionRequest;

import java.util.List;

public interface RecurringIssueDetectionService {

    List<DetectionCandidateResponse> listCandidates(String status);

    int evaluateObservations();

    DetectionCandidateResponse reviewCandidate(Long candidateId, ReviewDetectionRequest request, UserPrincipal principal);

    ProblemResponse convertCandidateToProblem(Long candidateId, ConvertDetectionRequest request, UserPrincipal principal);
}
