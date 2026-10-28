package com.hyrrapp.modules.interviewer.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationRequest;
import com.hyrrapp.modules.interview.dto.InterviewEvaluationResponse;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interviewer.dto.*;

import java.util.List;
import java.util.Map;

public interface InterviewerService {

    Map<String, Object> getInterviewerDashboard(UserPrincipal principal, Long companyId);

    SidebarSummaryResponse getSidebarSummary(UserPrincipal principal);

    PageResponse<InterviewResponse> getMyInterviews(int page, int size, String filter, String status, String search, UserPrincipal principal);

    InterviewResponse getInterviewDetails(Long interviewId, UserPrincipal principal);

    InterviewerJobContextDto getJobContext(Long interviewId, UserPrincipal principal);

    PageResponse<InterviewerCandidateDto> getAssignedCandidates(String search, String job, int page, int size, UserPrincipal principal);

    InterviewerCandidateDetailDto getCandidateDetail(Long candidateId, UserPrincipal principal);

    Map<String, Object> getEvaluations(String tab, UserPrincipal principal);

    InterviewEvaluationResponse submitEvaluation(Long interviewId, InterviewEvaluationRequest request, UserPrincipal principal);

    Map<String, Object> saveEvaluationDraft(Long interviewId, Map<String, Object> draftData, UserPrincipal principal);

    Map<String, Object> getEvaluationDraft(Long interviewId, UserPrincipal principal);

    InterviewEvaluationResponse getEvaluation(Long interviewId, UserPrincipal principal);

    InterviewNoteResponse addInterviewNote(Long interviewId, InterviewNoteRequest request, UserPrincipal principal);

    List<InterviewNoteResponse> getInterviewNotes(Long interviewId, UserPrincipal principal);
}
