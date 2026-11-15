package com.hyrrapp.modules.support.quality.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "sq_form_versions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class QualityFormVersionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "version_id", nullable = false, unique = true, length = 64)
    private String versionId;

    @Column(name = "form_id", nullable = false, length = 64)
    private String formId;

    @Column(name = "version_number", nullable = false)
    private Integer versionNumber;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PUBLISHED";

    @Column(name = "form_snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String formSnapshotJson;

    @Column(name = "published_by_id", nullable = false)
    private Long publishedById;

    @Column(name = "published_at", nullable = false)
    @Builder.Default
    private LocalDateTime publishedAt = LocalDateTime.now();

    @Column(name = "retired_at")
    private LocalDateTime retiredAt;
}

