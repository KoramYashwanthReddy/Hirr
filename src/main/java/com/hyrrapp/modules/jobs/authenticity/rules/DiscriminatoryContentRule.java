package com.hyrrapp.modules.jobs.authenticity.rules;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class DiscriminatoryContentRule implements JobRiskRule {

    public static final String RULE_ID = "R-DISC-LANG";
    public static final String RULE_NAME = "Discriminatory or Non-Inclusive Content";

    private static final List<String> DISCRIMINATORY_TERMS = List.of(
            "female candidates only",
            "male candidates only",
            "female only",
            "male only",
            "only female",
            "only male",
            "strictly unmarried",
            "only married",
            "only unmarried",
            "caste preference",
            "religion preference"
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

        String combinedText = ((job.getTitle() != null ? job.getTitle() : "") + " " +
                               (job.getDescription() != null ? job.getDescription() : "") + " " +
                               (job.getRequiredQualifications() != null ? job.getRequiredQualifications() : "")).toLowerCase();

        for (String term : DISCRIMINATORY_TERMS) {
            if (combinedText.contains(term)) {
                int index = combinedText.indexOf(term);
                int start = Math.max(0, index - 30);
                int end = Math.min(combinedText.length(), index + term.length() + 30);
                String snippet = combinedText.substring(start, end).trim();

                return JobRiskRuleResult.builder()
                        .triggered(true)
                        .ruleId(RULE_ID)
                        .ruleName(RULE_NAME)
                        .severity("HIGH")
                        .points(35)
                        .requiresReview(false)
                        .reason("Job listing contains explicit discriminatory restrictions violating equal employment opportunity policies.")
                        .evidenceSnippet("Matched term: '" + term + "' in context: \"..." + snippet + "...\"")
                        .build();
            }
        }

        return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
    }
}
