package com.hyrrapp.modules.user.service.impl;

import com.hyrrapp.modules.user.service.DataRetentionService;
import com.hyrrapp.modules.user.service.UserDataLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataRetentionServiceImpl implements DataRetentionService {

    private final UserDataLifecycleService userDataLifecycleService;

    @Override
    @Scheduled(cron = "${app.retention.export-cleanup-cron:0 0 * * * ?}") // Every hour
    public int cleanupExpiredDataExports() {
        log.debug("Running scheduled cleanup for expired personal data exports...");
        return userDataLifecycleService.cleanupExpiredExports();
    }

    @Override
    @Scheduled(cron = "${app.retention.deletion-process-cron:0 0 2 * * ?}") // Daily at 2 AM
    public int processScheduledAccountDeletions() {
        log.debug("Running scheduled execution for accounts past deletion grace period...");
        return userDataLifecycleService.processEligibleDeletions();
    }
}
