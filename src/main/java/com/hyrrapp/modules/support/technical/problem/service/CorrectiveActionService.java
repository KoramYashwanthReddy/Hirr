package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.CorrectiveActionRequest;
import com.hyrrapp.modules.support.technical.problem.dto.CorrectiveActionResponse;
import com.hyrrapp.modules.support.technical.problem.dto.UpdateCorrectiveActionRequest;

import java.util.List;

public interface CorrectiveActionService {

    List<CorrectiveActionResponse> listActions(Long problemId);

    CorrectiveActionResponse createAction(Long problemId, CorrectiveActionRequest request, UserPrincipal principal);

    CorrectiveActionResponse updateAction(Long problemId, String actionReference, UpdateCorrectiveActionRequest request, UserPrincipal principal);
}
