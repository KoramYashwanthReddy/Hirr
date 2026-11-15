package com.hyrrapp.modules.support.improvement.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.CreateProcessProposalRequest;
import com.hyrrapp.modules.support.improvement.dto.ProcessInitiativeDto;
import com.hyrrapp.modules.support.improvement.dto.ReviewProcessProposalRequest;
import com.hyrrapp.modules.support.improvement.dto.RollbackProcessRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProcessOptimizationService {

    ProcessInitiativeDto createProposal(CreateProcessProposalRequest request, UserPrincipal principal);

    ProcessInitiativeDto reviewProposal(String initiativeId, ReviewProcessProposalRequest request, UserPrincipal principal);

    ProcessInitiativeDto startPilot(String initiativeId, UserPrincipal principal);

    ProcessInitiativeDto completeInitiative(String initiativeId, String outcomeSummary, UserPrincipal principal);

    ProcessInitiativeDto rollbackInitiative(String initiativeId, RollbackProcessRequest request, UserPrincipal principal);

    ProcessInitiativeDto getInitiative(String initiativeId);

    Page<ProcessInitiativeDto> searchInitiatives(String companyId, String status, Pageable pageable);
}

