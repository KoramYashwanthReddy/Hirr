package com.hyrrapp.modules.jobs.authenticity.rules;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobRiskRuleContext {
    private JobPosting job;
    private boolean employerVerified;
    private long recentDuplicateCount;
    private long reportedAbuseCount;
}
