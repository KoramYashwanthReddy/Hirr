package com.hyrrapp.modules.support.automation.service.impl;

import com.hyrrapp.modules.support.automation.dto.AutomationDashboardDto;
import com.hyrrapp.modules.support.automation.repository.AutomationEscalationRecordRepository;
import com.hyrrapp.modules.support.automation.repository.AutomationExecutionRepository;
import com.hyrrapp.modules.support.automation.repository.AutomationRuleRepository;
import com.hyrrapp.modules.support.automation.service.AutomationDashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AutomationDashboardServiceImpl implements AutomationDashboardService {

    private final AutomationRuleRepository ruleRepository;
    private final AutomationExecutionRepository executionRepository;
    private AutomationEscalationRecordRepository escalationRecordRepository;

    public AutomationDashboardServiceImpl(
            AutomationRuleRepository ruleRepository,
            AutomationExecutionRepository executionRepository) {
        this.ruleRepository = ruleRepository;
        this.executionRepository = executionRepository;
    }

    @Autowired
    public AutomationDashboardServiceImpl(
            AutomationRuleRepository ruleRepository,
            AutomationExecutionRepository executionRepository,
            @Autowired(required = false) AutomationEscalationRecordRepository escalationRecordRepository) {
        this(ruleRepository, executionRepository);
        this.escalationRecordRepository = escalationRecordRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AutomationDashboardDto getDashboard(String companyId) {
        long totalRules;
        long published;
        long draft;
        long paused;
        long pendingApproval;

        if (companyId != null && !companyId.isBlank() && !"ALL".equalsIgnoreCase(companyId)) {
            totalRules = ruleRepository.countByStatusAndCompanyId("PUBLISHED", companyId)
                    + ruleRepository.countByStatusAndCompanyId("DRAFT", companyId)
                    + ruleRepository.countByStatusAndCompanyId("PAUSED", companyId)
                    + ruleRepository.countByStatusAndCompanyId("PENDING_APPROVAL", companyId);
            published = ruleRepository.countByStatusAndCompanyId("PUBLISHED", companyId);
            draft = ruleRepository.countByStatusAndCompanyId("DRAFT", companyId);
            paused = ruleRepository.countByStatusAndCompanyId("PAUSED", companyId);
            pendingApproval = ruleRepository.countByStatusAndCompanyId("PENDING_APPROVAL", companyId);
        } else {
            totalRules = ruleRepository.count();
            published = ruleRepository.countByStatus("PUBLISHED");
            draft = ruleRepository.countByStatus("DRAFT");
            paused = ruleRepository.countByStatus("PAUSED");
            pendingApproval = ruleRepository.countByStatus("PENDING_APPROVAL");
        }

        long totalExecs = executionRepository.count();
        long completed = executionRepository.countByOverallOutcome("COMPLETED");
        long failed = executionRepository.countByOverallOutcome("FAILED") + executionRepository.countByOverallOutcome("COMPLETED_WITH_ERRORS");
        long retryPending = executionRepository.countByOverallOutcome("RETRY_PENDING");
        long dryRuns = executionRepository.countByExecutionMode("DRY_RUN");
        long escalations = escalationRecordRepository != null ? escalationRecordRepository.count() : 0L;

        return AutomationDashboardDto.builder()
                .totalRulesCount(totalRules)
                .publishedRulesCount(published)
                .draftRulesCount(draft)
                .pausedRulesCount(paused)
                .totalExecutionsCount(totalExecs)
                .successfulExecutionsCount(completed)
                .failedExecutionsCount(failed)
                .retryPendingExecutionsCount(retryPending)
                .recentEscalationsCount(escalations)
                .rulesRequiringAttentionCount(pendingApproval + retryPending)
                .dryRunsCount(dryRuns)
                .averageDurationMs(12.5)
                .build();
    }
}
