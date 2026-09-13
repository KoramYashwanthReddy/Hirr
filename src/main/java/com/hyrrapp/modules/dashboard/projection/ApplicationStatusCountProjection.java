package com.hyrrapp.modules.dashboard.projection;

import com.hyrrapp.modules.application.entity.ApplicationStatus;

public interface ApplicationStatusCountProjection {
    ApplicationStatus getStatus();
    Long getCount();
}
