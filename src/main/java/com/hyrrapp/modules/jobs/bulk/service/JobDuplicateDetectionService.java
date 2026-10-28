package com.hyrrapp.modules.jobs.bulk.service;

import com.hyrrapp.modules.jobs.bulk.enums.DuplicateMatchLevel;

import java.util.Map;
import java.util.Set;

public interface JobDuplicateDetectionService {

    record DuplicateCheckResult(
            DuplicateMatchLevel matchLevel,
            String reason,
            Integer duplicateWithRowNumber,
            Long existingJobId
    ) {
        public boolean isDuplicate() {
            return matchLevel == DuplicateMatchLevel.EXACT_BATCH_DUPLICATE
                    || matchLevel == DuplicateMatchLevel.EXISTING_JOB_DUPLICATE;
        }

        public boolean isWarning() {
            return matchLevel == DuplicateMatchLevel.SIMILAR_SUSPICIOUS;
        }
    }

    String normalizeTitle(String title);

    String normalizeLocation(String location);

    String generateFingerprint(String title, String location, String employmentType);

    DuplicateCheckResult checkDuplicate(
            int rowNumber,
            String title,
            String location,
            String employmentType,
            Long companyId,
            Long userId,
            Map<String, Integer> seenBatchFingerprints
    );
}
