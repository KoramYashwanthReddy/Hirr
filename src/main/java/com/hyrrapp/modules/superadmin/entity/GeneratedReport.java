package com.hyrrapp.modules.superadmin.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "generated_reports",
        indexes = {
                @Index(name = "idx_report_category", columnList = "category"),
                @Index(name = "idx_report_generated_at", columnList = "generated_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GeneratedReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "type", length = 100)
    private String type;

    @Column(name = "category", nullable = false, length = 50)
    private String category;

    @Column(name = "format", nullable = false, length = 20)
    private String format;

    @Column(name = "generated_by", nullable = false, length = 100)
    private String generatedBy;

    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "file_size_kb")
    private Long fileSizeKb;

    @Column(name = "status", nullable = false, length = 30)
    private String status;

    @Column(name = "integrity_hash", length = 100)
    private String integrityHash;

    @Column(name = "content_data", columnDefinition = "BYTEA")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARBINARY)
    private byte[] contentData;
}
