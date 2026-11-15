package com.hyrrapp.modules.jobs.postlaunch.service;

import com.hyrrapp.modules.jobs.postlaunch.dto.CreateProposalRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.ProposalDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.ReviewProposalRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.UpdateProposalProgressRequest;
import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ContinuousImprovementGovernanceService {

    ProposalDto submitProposal(CreateProposalRequest request, String authorEmail);

    ProposalDto getProposalByRef(String proposalRef);

    Page<ProposalDto> getProposals(ProposalStatus status, Pageable pageable);

    ProposalDto reviewProposal(String proposalRef, ReviewProposalRequest request, String reviewerEmail);

    ProposalDto updateProposalProgress(String proposalRef, UpdateProposalProgressRequest request, String actorEmail);
}

