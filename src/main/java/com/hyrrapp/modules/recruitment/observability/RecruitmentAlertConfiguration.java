package com.hyrrapp.modules.recruitment.observability;

import com.hyrrapp.common.observability.alert.AlertCategory;
import com.hyrrapp.common.observability.alert.AlertEvaluationEngine;
import com.hyrrapp.common.observability.alert.AlertRule;
import com.hyrrapp.common.observability.alert.AlertSeverity;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Registers standardized recruitment operational alert rules with AlertEvaluationEngine (Module 43).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RecruitmentAlertConfiguration {

    private final AlertEvaluationEngine alertEvaluationEngine;

    @PostConstruct
    public void registerRecruitmentAlertRules() {
        alertEvaluationEngine.registerRule(AlertRule.builder()
                .ruleName("RecruitmentOutboxBacklogSpike")
                .category(AlertCategory.DEPENDENCY)
                .severity(AlertSeverity.SEV_2_MAJOR)
                .metricName("hyrrapp.recruitment.outbox.backlog")
                .operator(">")
                .threshold(50.0)
                .evaluationWindowSeconds(120)
                .summary("Recruitment transactional outbox backlog exceeded 50 pending events")
                .description("Recruitment events are accumulating in outbox_events without timely publication.")
                .runbookUrl("docs/recruitment/module-43/incident-runbooks.md#runbook-06-outbox-backlog-growth")
                .build());

        alertEvaluationEngine.registerRule(AlertRule.builder()
                .ruleName("RecruitmentTransitionConflictSurge")
                .category(AlertCategory.AVAILABILITY)
                .severity(AlertSeverity.SEV_2_MAJOR)
                .metricName("hyrrapp.recruitment.transitions.conflicts.rate")
                .operator(">")
                .threshold(5.0)
                .evaluationWindowSeconds(60)
                .summary("Elevated candidate stage transition conflicts / optimistic lock failures")
                .description("High rate of concurrent recruiter updates on identical candidate applications.")
                .runbookUrl("docs/recruitment/module-43/incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate")
                .build());

        alertEvaluationEngine.registerRule(AlertRule.builder()
                .ruleName("RecruitmentInterviewBookingCollisions")
                .category(AlertCategory.AVAILABILITY)
                .severity(AlertSeverity.SEV_3_MODERATE)
                .metricName("hyrrapp.recruitment.interview.conflicts")
                .operator(">")
                .threshold(0.0)
                .evaluationWindowSeconds(60)
                .summary("Interview schedule double-booking conflict detected")
                .description("Recruiter or candidate attempted to book an already occupied interviewer slot.")
                .runbookUrl("docs/recruitment/module-43/incident-runbooks.md#runbook-07-repeated-event-consumer-failures")
                .build());

        alertEvaluationEngine.registerRule(AlertRule.builder()
                .ruleName("RecruitmentApplicationSubmissionFailureRate")
                .category(AlertCategory.AVAILABILITY)
                .severity(AlertSeverity.SEV_2_MAJOR)
                .metricName("hyrrapp.recruitment.application.submissions.failure_rate")
                .operator(">")
                .threshold(10.0)
                .evaluationWindowSeconds(180)
                .summary("Application submission failure rate exceeds 10%")
                .description("Candidates are experiencing validation errors or transactional submission failures.")
                .runbookUrl("docs/recruitment/module-43/incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate")
                .build());

        alertEvaluationEngine.registerRule(AlertRule.builder()
                .ruleName("RecruitmentOfferProcessingFailure")
                .category(AlertCategory.AVAILABILITY)
                .severity(AlertSeverity.SEV_1_CRITICAL)
                .metricName("hyrrapp.recruitment.offers.failures")
                .operator(">")
                .threshold(0.0)
                .evaluationWindowSeconds(60)
                .summary("Critical failure in job offer generation or acceptance workflow")
                .description("Job offer lifecycle operation failed unexpectedly during compensation or signing.")
                .runbookUrl("docs/recruitment/module-43/incident-runbooks.md#runbook-05-elevated-api-latency-or-error-rate")
                .build());

        log.info("Initialized 5 recruitment domain alert rules in AlertEvaluationEngine");
    }
}
