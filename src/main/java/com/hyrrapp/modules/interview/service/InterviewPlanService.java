package com.hyrrapp.modules.interview.service;

import com.hyrrapp.modules.interview.dto.*;

import java.util.List;

public interface InterviewPlanService {

    InterviewPlanDto createPlan(Long companyId, CreateInterviewPlanRequest request, Long userId);

    InterviewPlanDto getPlan(Long companyId, Long planId);

    List<InterviewPlanDto> listPlans(Long companyId, Long jobId);

    InterviewPlanDto activatePlan(Long companyId, Long planId);

    InterviewPlanDto archivePlan(Long companyId, Long planId);

    InterviewPlanRoundDto addRound(Long companyId, Long planId, CreateRoundRequest request);

    InterviewPlanRoundDto updateRound(Long companyId, Long planId, Long roundId, CreateRoundRequest request);

    void deleteRound(Long companyId, Long planId, Long roundId);

    List<InterviewPlanRoundDto> reorderRounds(Long companyId, Long planId, ReorderRoundsRequest request);

    InterviewResponse planInterviewForApplication(Long companyId, Long applicationId, PlanInterviewForApplicationRequest request, Long userId);

    InterviewAssignmentDto assignInterviewer(Long companyId, Long interviewId, AssignInterviewerRequest request, Long assignedByUserId);

    InterviewAssignmentDto reassignInterviewer(Long companyId, Long interviewId, Long assignmentId, ReassignInterviewerRequest request, Long reassignedByUserId);

    void removeAssignment(Long companyId, Long interviewId, Long assignmentId, String reason, Long removedByUserId);

    List<InterviewAssignmentDto> getInterviewAssignments(Long companyId, Long interviewId);

    List<InterviewerCandidateDto> getEligibleInterviewers(Long companyId);
}

