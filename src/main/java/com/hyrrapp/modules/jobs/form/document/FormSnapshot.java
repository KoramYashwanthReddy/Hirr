package com.hyrrapp.modules.jobs.form.document;

import lombok.*;
import java.time.LocalDateTime;

/** Form metadata embedded in a job or company JSONB aggregate. */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FormSnapshot {
    private Long id;
    private Long companyId;
    private Long jobId;
    private String name;
    private String description;
    @Builder.Default private Boolean isTemplate = false;
    private String templateCategory;
    @Builder.Default private Integer currentDraftVersion = 1;
    private Integer publishedVersion;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
