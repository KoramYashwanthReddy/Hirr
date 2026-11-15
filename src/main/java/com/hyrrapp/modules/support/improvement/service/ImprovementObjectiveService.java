package com.hyrrapp.modules.support.improvement.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface ImprovementObjectiveService {

    ImprovementObjectiveDto addObjective(String planId, CreateObjectiveRequest request, UserPrincipal principal);

    ImprovementObjectiveDto updateObjective(String objectiveId, UpdateObjectiveRequest request, UserPrincipal principal);

    List<ImprovementObjectiveDto> getObjectivesByPlan(String planId);

    ImprovementActionDto addAction(String planId, CreateActionRequest request, UserPrincipal principal);

    ImprovementActionDto updateActionStatus(String actionId, UpdateActionStatusRequest request, UserPrincipal principal);

    List<ImprovementActionDto> getActionsByPlan(String planId);

    Page<ImprovementActionDto> searchActions(Long assignedOwnerId, String status, Pageable pageable);
}

