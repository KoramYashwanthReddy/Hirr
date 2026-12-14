package com.hyrrapp.modules.jobs.bulk.document;

import com.hyrrapp.modules.jobs.bulk.enums.BulkRowStatus;
import com.hyrrapp.modules.jobs.bulk.enums.DuplicateMatchLevel;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkRowProgress {


    private Long id;

    private Long batchId;

    private int rowNumber;

    private String jobTitle;


    private BulkRowStatus status;


    @Builder.Default
    private DuplicateMatchLevel duplicateMatchLevel = DuplicateMatchLevel.NONE;

    private String duplicateReason;

    private Long createdJobId;

    private String validationErrorsJson;

    private String warningsJson;

    private String rawDataJson;

    @Builder.Default
    private Instant createdAt = Instant.now();
}
