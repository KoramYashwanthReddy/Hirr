package com.hyrrapp.modules.jobs.authenticity.rules;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UpfrontFeePaymentRule implements JobRiskRule {

    public static final String RULE_ID = "R-PAY-UPFRONT-FEE";
    public static final String RULE_NAME = "Prohibited Upfront Fee or Deposit Request";

    private static final List<String> PROHIBITED_PAYMENT_TERMS = List.of(
            "application fee",
            "training fee",
            "registration fee",
            "security deposit",
            "wire transfer",
            "western union",
            "cryptocurrency",
            "buy equipment",
            "purchase equipment",
            "bank deposit",
            "processing fee",
            "starter kit",
            "pay upfront",
            "deposit required",
            "refundable deposit",
            "refundable fee",
            "send money"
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
                               (job.getResponsibilities() != null ? job.getResponsibilities() : "")).toLowerCase();

        for (String term : PROHIBITED_PAYMENT_TERMS) {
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
                        .reason("Job listing contains prohibited requests for candidate monetary payment, fee deposit, or equipment purchase.")
                        .evidenceSnippet("Matched term: '" + term + "' in context: \"..." + snippet + "...\"")
                        .build();
            }
        }

        return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
    }
}
