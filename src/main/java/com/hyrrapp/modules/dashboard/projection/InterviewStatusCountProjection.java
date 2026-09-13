package com.hyrrapp.modules.dashboard.projection;

import com.hyrrapp.modules.interview.entity.InterviewStatus;

public interface InterviewStatusCountProjection {
    InterviewStatus getStatus();
    Long getCount();
}
