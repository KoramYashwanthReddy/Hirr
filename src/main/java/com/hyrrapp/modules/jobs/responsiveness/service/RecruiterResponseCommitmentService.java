package com.hyrrapp.modules.jobs.responsiveness.service;

import com.hyrrapp.modules.jobs.responsiveness.dto.CreateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.dto.RecruiterResponseCommitmentDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.UpdateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;

import java.util.List;
import java.util.Optional;

public interface RecruiterResponseCommitmentService {

    RecruiterResponseCommitmentDto createCommitment(CreateCommitmentRequest request, String actorEmail);

    RecruiterResponseCommitmentDto updateCommitment(Long commitmentId, UpdateCommitmentRequest request, String actorEmail);

    RecruiterResponseCommitmentDto activateCommitment(Long commitmentId, String actorEmail);

    RecruiterResponseCommitmentDto withdrawCommitment(Long commitmentId, String actorEmail);

    List<RecruiterResponseCommitmentDto> getCommitmentsForCompany(Long companyId, String actorEmail);

    Optional<RecruiterResponseCommitment> resolveEffectiveCommitmentEntity(Long jobId, Long companyId);

    Optional<RecruiterResponseCommitmentDto> getEffectiveCommitmentForJob(Long jobId);

    Optional<RecruiterResponseCommitmentDto> getEffectiveCommitmentForCompany(Long companyId);
}

