package com.hyrrapp.modules.featureflag.service;

public interface FeatureScheduleExecutionEngine {

    int processDueSchedules();

    boolean executeSchedule(Long scheduleId, boolean isManualRetry, String executor);

    int recoverStaleExecutingClaims(long staleThresholdMinutes);
}
