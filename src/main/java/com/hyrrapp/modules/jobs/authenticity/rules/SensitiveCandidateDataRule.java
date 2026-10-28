package com.hyrrapp.modules.jobs.authenticity.rules;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SensitiveCandidateDataRule implements JobRiskRule {

    public static final String RULE_ID = "R-SENS-DATA";
    public static final String RULE_NAME = "Prohibited Pre-Hire Sensitive Candidate Data Request";

    private static final List<String> SENSITIVE_DATA_TERMS = List.of(
            "bank account number",
            "bank account details",
            "credit card",
            "debit card",
            "cvv",
            "pin number",
            "netbanking",
            "online banking password",
            "social security card photo",
            "passport scan upfront",
            "aadhaar card photo upfront",
            "send your otp",
            "share otp"
    );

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

        String combinedText = ((job.getDescription() != null ? job.getDescription() : "") + " " +
                               (job.getResponsibilities() != null ? job.getResponsibilities() : "") + " " +
                               (job.getRequiredQualifications() != null ? job.getRequiredQualifications() : "")).toLowerCase();

        for (String term : SENSITIVE_DATA_TERMS) {
            if (combinedText.contains(term)) {
                int index = combinedText.indexOf(term);
                int start = Math.max(0, index - 30);
                int end = Math.min(combinedText.length(), index + term.length() + 30);
                String snippet = combinedText.substring(start, end).trim();

                return JobRiskRuleResult.builder()
                        .triggered(true)
                        .ruleId(RULE_ID)
                        .ruleName(RULE_NAME)
                        .severity("CRITICAL")
                        .points(50)
                        .requiresReview(true)
                        .reason("Job listing requests sensitive financial, identity, or security credentials prior to hiring.")
                        .evidenceSnippet("Matched sensitive term: '" + term + "' in context: \"..." + snippet + "...\"")
                        .build();
            }
        }

        return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
    }
}
