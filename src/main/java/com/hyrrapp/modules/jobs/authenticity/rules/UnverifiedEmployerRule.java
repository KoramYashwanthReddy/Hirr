package com.hyrrapp.modules.jobs.authenticity.rules;

import org.springframework.stereotype.Component;

@Component
public class UnverifiedEmployerRule implements JobRiskRule {

    public static final String RULE_ID = "R-EMP-UNVERIFIED";
    public static final String RULE_NAME = "Unverified Employer / Missing Verification";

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
        if (!context.isEmployerVerified()) {
            return JobRiskRuleResult.builder()
                    .triggered(true)
                    .ruleId(RULE_ID)
                    .ruleName(RULE_NAME)
                    .severity("MEDIUM")
                    .points(25)
                    .requiresReview(false)
                    .reason("Job posted by an unverified employer or individual poster without validated business credentials.")
                    .evidenceSnippet("Employer verified status: false")
                    .build();
        }
        return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
    }
}
