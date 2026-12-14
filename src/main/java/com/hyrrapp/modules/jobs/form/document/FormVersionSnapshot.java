package com.hyrrapp.modules.jobs.form.document;

import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import lombok.*;
import java.time.LocalDateTime;

/** Immutable published or editable draft version embedded in form_schema. */
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class FormVersionSnapshot {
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
