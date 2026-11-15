package com.hyrrapp.modules.support.attachment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetentionEvaluationBatchResult {
    private int evaluatedCount;
    private int expiredCount;
    private int holdProtectedCount;
    private int quarantinedPreservedCount;
    private int deletedCount;
    private int failedCount;
    @Builder.Default
    private List<String> deletedAttachmentIds = new ArrayList<>();
    @Builder.Default
    private List<String> heldAttachmentIds = new ArrayList<>();
    @Builder.Default
    private List<String> failureMessages = new ArrayList<>();
}
