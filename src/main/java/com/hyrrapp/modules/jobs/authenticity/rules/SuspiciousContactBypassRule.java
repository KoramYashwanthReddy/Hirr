package com.hyrrapp.modules.jobs.authenticity.rules;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class SuspiciousContactBypassRule implements JobRiskRule {

    public static final String RULE_ID = "R-CONT-BYPASS";
    public static final String RULE_NAME = "Suspicious Contact or Platform Bypass";

    private static final List<String> BYPASS_CHANNELS = List.of(
            "whatsapp",
            "telegram",
            "dm on telegram",
            "text on whatsapp",
            "contact on whatsapp",
            "message on whatsapp",
            "reach me on whatsapp",
            "reach out on telegram",
            "inbox me on"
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
                               (job.getContactEmail() != null ? job.getContactEmail() : "")).toLowerCase();

        for (String channel : BYPASS_CHANNELS) {
            if (combinedText.contains(channel)) {
                int index = combinedText.indexOf(channel);
                int start = Math.max(0, index - 30);
                int end = Math.min(combinedText.length(), index + channel.length() + 30);
                String snippet = combinedText.substring(start, end).trim();

                return JobRiskRuleResult.builder()
                        .triggered(true)
                        .ruleId(RULE_ID)
                        .ruleName(RULE_NAME)
                        .severity("HIGH")
                        .points(30)
                        .requiresReview(false)
                        .reason("Job listing directs candidates to unverified external messaging channels (e.g. WhatsApp/Telegram).")
                        .evidenceSnippet("Matched bypass pattern: '" + channel + "' in context: \"..." + snippet + "...\"")
                        .build();
            }
        }

        // Suspicious free webmail in enterprise company listing
        if (job.getCompanyId() != null && job.getContactEmail() != null) {
            String contact = job.getContactEmail().toLowerCase().trim();
            if (contact.endsWith("@gmail.com") || contact.endsWith("@yahoo.com") || contact.endsWith("@hotmail.com")) {
                return JobRiskRuleResult.builder()
                        .triggered(true)
                        .ruleId(RULE_ID)
                        .ruleName(RULE_NAME)
                        .severity("MEDIUM")
                        .points(20)
                        .requiresReview(false)
                        .reason("Corporate enterprise job specifies a personal free webmail domain instead of a company domain.")
                        .evidenceSnippet("Contact email: " + job.getContactEmail())
                        .build();
            }
        }

        return JobRiskRuleResult.notTriggered(RULE_ID, RULE_NAME);
    }
}
