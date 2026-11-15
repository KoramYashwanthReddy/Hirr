package com.hyrrapp.modules.application.transparency.service;

import com.hyrrapp.modules.application.transparency.dto.ApplicationDeadlineDto;
import com.hyrrapp.modules.application.transparency.dto.ApplicationNextStepDto;
import com.hyrrapp.modules.application.transparency.dto.ApplicationTransparencySummaryDto;
import com.hyrrapp.modules.application.transparency.dto.CandidateTimelineEventDto;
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
     * Module 39: Retrieves the canonical, chronologically ordered candidate-visible timeline
     * for a job application with strict ownership validation, confidentiality filtering, and deduplication.
     */
    List<CandidateTimelineEventDto> getCandidateTimeline(Long applicationId, String actorEmail);

    /**
     * Module 39: Retrieves paginated candidate-visible timeline events.
     */
    List<CandidateTimelineEventDto> getCandidateTimeline(Long applicationId, String actorEmail, Integer page, Integer size);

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

    /**
     * Module 40: Retrieves contextual, actionable next-steps for an application
     * distinguishing candidate obligations from employer duties.
     */
    List<ApplicationNextStepDto> getNextSteps(Long applicationId, String actorEmail);

    /**
     * Module 40: Retrieves real, authoritative deadlines and scheduled events
     * associated with an application without fabricating unconfirmed dates.
     */
    List<ApplicationDeadlineDto> getDeadlines(Long applicationId, String actorEmail);
}
