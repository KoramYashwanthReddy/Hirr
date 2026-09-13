package com.hyrrapp.modules.company.entity;

import com.hyrrapp.modules.superadmin.entity.Company;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "company_documents",
        indexes = {
                @Index(name = "idx_company_docs_company_id", columnList = "company_id"),
                @Index(name = "idx_company_docs_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CompanyDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "doc_type", nullable = false, length = 100)
    private String docType;

    @Column(name = "file_size", nullable = false, length = 50)
    private String fileSize;

    @Column(name = "file_data", columnDefinition = "BYTEA")
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARBINARY)
    private byte[] fileData;

    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private String status = "VERIFIED";

    @Column(name = "uploaded_at", nullable = false)
    @Builder.Default
    private LocalDateTime uploadedAt = LocalDateTime.now();
}
