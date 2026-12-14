package com.hyrrapp.modules.hiringmanager.document;

import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class WorkflowTemplateSnapshot {
    private Long id;
    private Long companyId;
    private String name;
    private String department;
    @Builder.Default private Boolean isDefault = false;
    private String stagesJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Builder.Default private Long version = 0L;
}
