package com.hyrrapp.modules.application.transparency.service;

import com.hyrrapp.modules.application.transparency.dto.ApplicationTransparencySummaryDto;
import com.hyrrapp.modules.application.transparency.dto.CreateResponseCommitmentRequest;
import com.hyrrapp.modules.application.transparency.dto.ResponseCommitmentDto;
import com.hyrrapp.modules.application.transparency.dto.ReviseResponseCommitmentRequest;

import java.util.List;

public interface ApplicationTransparencyService {

    /**
     * Retrieves the candidate-facing transparent application summary, including human-readable status,
     * next expected steps, response commitment deadlines, and chronological candidate timeline.
     */
    ApplicationTransparencySummaryDto getApplicationTransparency(Long applicationId, String actorEmail);

    /**
     * Recruiter sets a structured response commitment for an application.
     */
    ResponseCommitmentDto createCommitment(Long applicationId, CreateResponseCommitmentRequest request, String actorEmail);

    /**
     * Recruiter revises an existing response commitment with explicit auditable reason.
     */
    ResponseCommitmentDto reviseCommitment(Long commitmentId, ReviseResponseCommitmentRequest request, String actorEmail);

    /**
     * Recruiter marks an existing response commitment as fulfilled / met.
     */
    ResponseCommitmentDto fulfillCommitment(Long commitmentId, String actorEmail);

    /**
     * Recruiter cancels an existing response commitment.
     */
    ResponseCommitmentDto cancelCommitment(Long commitmentId, String reason, String actorEmail);

    /**
     * Lists all response commitments for a specific application.
     */
    List<ResponseCommitmentDto> getCommitmentsForApplication(Long applicationId, String actorEmail);
}

