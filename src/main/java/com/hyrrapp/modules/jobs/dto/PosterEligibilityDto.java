package com.hyrrapp.modules.jobs.dto;

import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PosterEligibilityDto {
    private Long userId;
    private String email;
    private boolean accountActive;
    private PosterVerificationStatus verificationStatus;
    private String verificationStatusDisplayName;
    private boolean verified;
    private boolean canDraft;
    private boolean canPublish;
    private String message;
    private String nextStep;
    private LocalDateTime expiresAt;
    private String rejectionReason;

    // Subscription & Quota summary
    private String planTier;
    private Integer totalPostsAllocated;
    private Integer postsConsumed;
    private Integer maxActiveJobs;
    private Integer activeJobsCount;
    private Integer remainingPosts;
    private boolean canPostNewJob;
}
