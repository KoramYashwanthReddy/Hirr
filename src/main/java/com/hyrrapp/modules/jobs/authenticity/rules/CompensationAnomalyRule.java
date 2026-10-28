package com.hyrrapp.modules.jobs.authenticity.rules;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class CompensationAnomalyRule implements JobRiskRule {

    public static final String RULE_ID = "R-COMP-ANOMALY";
    public static final String RULE_NAME = "Compensation Anomaly or Inconsistency";

    @Override
    public String getRuleId() {
        return RULE_ID;
    }

    @Override
    public String getRuleName() {
        return RULE_NAME;
    }

    @Override
    public JobRiskRuleResult evaluate(JobRiskRuleContext context) {
        JobPosting job = context.getJob();
        if (job == null) {
            return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
        }

        BigDecimal min = job.getSalaryMin();
        BigDecimal max = job.getSalaryMax();

        if (min != null && max != null && min.compareTo(max) > 0) {
            return JobRiskRuleResult.builder()
                    .triggered(true)
                    .ruleId(RULE_ID)
                    .ruleName(RULE_NAME)
                    .severity("MEDIUM")
                    .points(20)
                    .requiresReview(false)
                    .reason("Minimum salary is strictly greater than maximum salary.")
                    .evidenceSnippet("SalaryMin=" + min + ", SalaryMax=" + max)
                    .build();
        }

        if ((min != null && min.compareTo(BigDecimal.ZERO) < 0) || (max != null && max.compareTo(BigDecimal.ZERO) < 0)) {
            return JobRiskRuleResult.builder()
                    .triggered(true)
                    .ruleId(RULE_ID)
                    .ruleName(RULE_NAME)
                    .severity("MEDIUM")
                    .points(20)
                    .requiresReview(false)
                    .reason("Negative salary compensation values specified.")
                    .evidenceSnippet("SalaryMin=" + min + ", SalaryMax=" + max)
                    .build();
        }

        // Outlier hourly compensation
        String payPeriod = job.getPayPeriod() != null ? job.getPayPeriod().toUpperCase() : "ANNUAL";
        if ("HOURLY".equalsIgnoreCase(payPeriod) && max != null && max.compareTo(new BigDecimal("5000")) > 0) {
            return JobRiskRuleResult.builder()
                    .triggered(true)
                    .ruleId(RULE_ID)
                    .ruleName(RULE_NAME)
                    .severity("MEDIUM")
                    .points(20)
                    .requiresReview(false)
                    .reason("Anomalous hourly compensation rate exceeding realistic industry norms.")
                    .evidenceSnippet("Hourly rate=" + max)
                    .build();
        }

        return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
    }
}
