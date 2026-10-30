package com.hyrrapp.modules.candidate.interviewprep.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.candidate.interviewprep.dto.*;
import com.hyrrapp.modules.candidate.interviewprep.entity.PracticeCategory;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepPlanStatus;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceCategory;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CandidateInterviewPrepService {

    PrepDashboardDto getDashboard(User candidate);

    PrepEntitlementDto getEntitlements(User candidate);

    Page<PrepPlanDto> listPlans(User candidate, PrepPlanStatus status, Pageable pageable);

    PrepPlanDto getPlan(User candidate, Long planId);

    PrepPlanDto createPlan(User candidate, CreatePrepPlanRequest request);

    PrepPlanDto updatePlan(User candidate, Long planId, UpdatePrepPlanRequest request);

    PrepPlanDto completePlan(User candidate, Long planId, boolean completed);

    PrepPlanDto duplicatePlan(User candidate, Long planId);

    void deletePlan(User candidate, Long planId);

    PrepChecklistItemDto addChecklistItem(User candidate, Long planId, CreateChecklistItemRequest request);

    PrepChecklistItemDto updateChecklistItem(User candidate, Long itemId, UpdateChecklistItemRequest request);

    void deleteChecklistItem(User candidate, Long itemId);

    Page<PrepResourceDto> listResources(User candidate, PrepResourceCategory category, PrepResourceType resourceType, String search, Pageable pageable);

    void bookmarkResource(User candidate, Long resourceId, boolean bookmark);

    PracticeSessionDto logPracticeSession(User candidate, LogPracticeSessionRequest request);

    Page<PracticeSessionDto> listPracticeSessions(User candidate, PracticeCategory category, Pageable pageable);

    PracticeHistorySummaryDto getPracticeHistorySummary(User candidate);

    void deletePracticeSession(User candidate, Long sessionId);

    List<PrivateNoteDto> listNotes(User candidate, Long planId, Long interviewId, Long applicationId);

    PrivateNoteDto createNote(User candidate, CreatePrivateNoteRequest request);

    PrivateNoteDto updateNote(User candidate, Long noteId, CreatePrivateNoteRequest request);

    void deleteNote(User candidate, Long noteId);

    List<PrepTemplateDto> listTemplates(User candidate);

    PrepPlanDto applyTemplate(User candidate, ApplyTemplateRequest request);
}

