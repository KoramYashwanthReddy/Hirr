package com.hyrrapp.modules.dashboard.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecentActivityResponse {

    private String type;
    private Long applicationId;
    private Long interviewId;
    private String description;
    private LocalDateTime timestamp;
}
