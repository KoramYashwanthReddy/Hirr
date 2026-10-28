package com.hyrrapp.modules.interviewer.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SidebarSummaryResponse {
    private long todayInterviews;
    private long pendingEvaluations;
    private long unreadNotifications;
}
