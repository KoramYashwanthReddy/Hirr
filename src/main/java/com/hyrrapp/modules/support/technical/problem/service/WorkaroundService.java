package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.UpdateWorkaroundStatusRequest;
import com.hyrrapp.modules.support.technical.problem.dto.WorkaroundRequest;
import com.hyrrapp.modules.support.technical.problem.dto.WorkaroundResponse;

import java.util.List;

public interface WorkaroundService {

    List<WorkaroundResponse> listWorkarounds(Long problemId);

    WorkaroundResponse proposeWorkaround(Long problemId, WorkaroundRequest request, UserPrincipal principal);

    WorkaroundResponse updateWorkaroundStatus(Long problemId, String workaroundReference, UpdateWorkaroundStatusRequest request, UserPrincipal principal);

    List<WorkaroundResponse> getActiveWorkarounds(Long problemId);
}
