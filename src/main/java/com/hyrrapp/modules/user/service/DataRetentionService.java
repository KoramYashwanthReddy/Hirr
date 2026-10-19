package com.hyrrapp.modules.user.service;

public interface DataRetentionService {
    int cleanupExpiredDataExports();
    int processScheduledAccountDeletions();
}
