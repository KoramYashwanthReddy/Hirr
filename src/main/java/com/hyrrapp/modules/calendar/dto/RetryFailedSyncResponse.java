package com.hyrrapp.modules.calendar.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetryFailedSyncResponse {
    private int totalAttempted;
    private int totalSucceeded;
    private int totalFailed;
    private int retriedCount;
    private int succeededCount;
    private int failedCount;
    private List<String> details;
}
