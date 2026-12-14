package com.hyrrapp.jobs.form.document;

import com.hyrrapp.jobs.form.enums.JobFormVersionStatus;
import lombok.*;
import java.time.LocalDateTime;

/** Immutable published or editable draft version embedded in form_schema. */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class JobFormVersion {
    private Long id;
    private Long formId;
    private Integer versionNumber;
    private JobFormVersionStatus status;
    private String schemaJson;
    private LocalDateTime publishedAt;
    private String publishedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
