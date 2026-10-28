package com.hyrrapp.modules.jobs.authenticity.rules;

public interface JobRiskRule {
    String getRuleId();
    String getRuleName();
    JobRiskRuleResult evaluate(JobRiskRuleContext context);
}
