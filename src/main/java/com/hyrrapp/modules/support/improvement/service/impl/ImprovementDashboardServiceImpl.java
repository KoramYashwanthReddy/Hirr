package com.hyrrapp.modules.support.improvement.service.impl;

import com.hyrrapp.modules.support.improvement.dto.ImprovementDashboardDto;
import com.hyrrapp.modules.support.improvement.repository.*;
import com.hyrrapp.modules.support.improvement.service.ImprovementDashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class ImprovementDashboardServiceImpl implements ImprovementDashboardService {

    private final ImprovementPlanRepository planRepository;
    private final ImprovementActionRepository actionRepository;
    private final CoachingSessionRepository sessionRepository;
    private final FollowUpAssessmentRepository assessmentRepository;
    private final ProcessInitiativeRepository initiativeRepository;

    @Override
    @Transactional(readOnly = true)
    public ImprovementDashboardDto getDashboard(String companyId) {
        long activePlans = planRepository.countActivePlans(companyId);
        long pendingApprovalPlans = planRepository.countByCompanyAndStatus(companyId, "PENDING_APPROVAL");
        long openActions = actionRepository.countOpenActions();
        long overdueActions = actionRepository.countOverdueActions(LocalDate.now());
        long upcomingCoaching = sessionRepository.countUpcomingSessions(LocalDateTime.now());
        long completedCoaching = sessionRepository.countCompletedSessions();
        long assessmentsDue = assessmentRepository.countUnverifiedAssessments();
        long verifiedAchieved = assessmentRepository.countVerifiedAchieved();
        long activeProcesses = initiativeRepository.countByCompanyAndStatus(companyId, "IN_PROGRESS");
        long pendingProcesses = initiativeRepository.countAwaitingApproval();

        return ImprovementDashboardDto.builder()
                .activePlans(activePlans)
                .pendingApprovalPlans(pendingApprovalPlans)
                .openActionItems(openActions)
                .overdueActionItems(overdueActions)
                .upcomingCoachingSessions(upcomingCoaching)
                .completedCoachingSessions(completedCoaching)
                .assessmentsDue(assessmentsDue)
                .verifiedImprovementsAchieved(verifiedAchieved)
                .activeProcessInitiatives(activeProcesses)
                .initiativesAwaitingApproval(pendingProcesses)
                .build();
    }
}

