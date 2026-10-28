package com.hyrrapp.modules.jobs.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobStarStatusResponse {
    private Long jobId;
    private boolean starred;
    private long totalStars;
    private LocalDateTime starredAt;
}
