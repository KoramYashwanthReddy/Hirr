package com.hyrrapp.modules.dashboard.dto;

import com.hyrrapp.modules.interview.entity.InterviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewStatusCountResponse {

    private InterviewStatus status;
    private long count;
}
