package com.hyrrapp.modules.jobs.authenticity.rules;

import org.springframework.stereotype.Component;

@Component
public class DuplicatePostingSpamRule implements JobRiskRule {

    public static final String RULE_ID = "R-DUP-SPAM";
    public static final String RULE_NAME = "Repetitive or Duplicate Posting Spam";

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
        if (context.getRecentDuplicateCount() > 1) {
            return JobRiskRuleResult.builder()
                    .triggered(true)
                    .ruleId(RULE_ID)
                    .ruleName(RULE_NAME)
                    .severity("MEDIUM")
                    .points(25)
                    .requiresReview(false)
                    .reason("Identical or repetitive job postings detected from the same employer within a short window.")
                    .evidenceSnippet("Duplicate count=" + context.getRecentDuplicateCount())
                    .build();
        }
        return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
    }
}
