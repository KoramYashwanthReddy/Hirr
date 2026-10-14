package com.hyrrapp.modules.integration.imports.dto;

import com.hyrrapp.modules.integration.imports.entity.ImportItem;
import com.hyrrapp.modules.integration.imports.model.ImportItemStatus;
import lombok.Builder;
import lombok.Getter;
import java.time.LocalDateTime;

@Getter @Builder
public class ImportItemDto {
    private Long id; private Long runId; private String resourceType; private String externalResourceId;
    private ImportItemStatus status; private Long internalResourceId; private String reasonCode; private String safeMessage; private LocalDateTime createdAt;
    public static ImportItemDto from(ImportItem item) { return builder().id(item.getId()).runId(item.getRunId()).resourceType(item.getResourceType()).externalResourceId(item.getExternalResourceId()).status(item.getStatus()).internalResourceId(item.getInternalResourceId()).reasonCode(item.getReasonCode()).safeMessage(item.getSafeMessage()).createdAt(item.getCreatedAt()).build(); }
}
