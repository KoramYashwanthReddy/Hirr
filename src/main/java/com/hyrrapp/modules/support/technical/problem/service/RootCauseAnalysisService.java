package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.*;

import java.util.List;

public interface RootCauseAnalysisService {

    List<HypothesisResponse> listHypotheses(Long problemId);

    HypothesisResponse addHypothesis(Long problemId, HypothesisRequest request, UserPrincipal principal);

    HypothesisResponse evaluateHypothesis(Long problemId, String hypothesisReference, EvaluateHypothesisRequest request, UserPrincipal principal);

    ProblemResponse confirmRootCause(Long problemId, ConfirmRootCauseRequest request, UserPrincipal principal);

    List<FiveWhysResponse> getFiveWhys(Long problemId);

    List<FiveWhysResponse> saveFiveWhys(Long problemId, FiveWhysRequest request, UserPrincipal principal);
}
