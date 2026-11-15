package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.CaseAssociationResponse;
import com.hyrrapp.modules.support.technical.problem.dto.LinkCaseRequest;

import java.util.List;

public interface ProblemCorrelationService {

    CaseAssociationResponse linkCase(Long problemId, LinkCaseRequest request, UserPrincipal principal);

    void unlinkCase(Long problemId, String caseId, UserPrincipal principal);

    List<CaseAssociationResponse> getLinkedCases(Long problemId);

    List<com.hyrrapp.modules.support.technical.problem.dto.ProblemResponse> getProblemsForCase(String caseId);
}
