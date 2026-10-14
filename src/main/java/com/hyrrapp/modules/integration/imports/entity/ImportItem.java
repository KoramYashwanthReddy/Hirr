package com.hyrrapp.modules.integration.imports.entity;

import com.hyrrapp.modules.integration.imports.model.ImportItemStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "integration_import_items", indexes = {
        @Index(name = "idx_import_item_run_status", columnList = "run_id, status"),
        @Index(name = "idx_import_item_external", columnList = "instance_id, external_resource_id")
})
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class ImportItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "run_id", nullable = false) private Long runId;
    @Column(name = "instance_id", nullable = false) private Long instanceId;
    @Column(name = "resource_type", nullable = false, length = 30) private String resourceType;
    @Column(name = "external_resource_id", nullable = false, length = 200) private String externalResourceId;
    @Enumerated(EnumType.STRING) @Column(name = "status", nullable = false, length = 30) private ImportItemStatus status;
    @Column(name = "internal_resource_id") private Long internalResourceId;
    @Column(name = "reason_code", length = 80) private String reasonCode;
    @Column(name = "safe_message", length = 500) private String safeMessage;
    @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
