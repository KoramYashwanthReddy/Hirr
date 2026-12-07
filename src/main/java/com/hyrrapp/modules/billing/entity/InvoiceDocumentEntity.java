package com.hyrrapp.modules.billing.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "billing_invoice_documents",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_inv_doc_version", columnNames = {"invoice_id", "document_version"})
        },
        indexes = {
                @Index(name = "idx_inv_doc_invoice", columnList = "invoice_id, document_version"),
                @Index(name = "idx_inv_doc_status", columnList = "status"),
                @Index(name = "idx_inv_doc_checksum", columnList = "checksum_sha256")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceDocumentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "invoice_id", nullable = false)
    private Long invoiceId;

    @Column(name = "document_type", nullable = false, length = 50)
    @Builder.Default
    private String documentType = "INVOICE_PDF";

    @Column(name = "document_version", nullable = false)
    @Builder.Default
    private Integer documentVersion = 1;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private InvoiceDocumentStatus status = InvoiceDocumentStatus.PENDING_GENERATION;

    @Column(name = "storage_provider", nullable = false, length = 50)
    @Builder.Default
    private String storageProvider = "LOCAL_FILESYSTEM";

    @Column(name = "storage_reference", length = 500)
    private String storageReference;

    @Column(name = "mime_type", nullable = false, length = 100)
    @Builder.Default
    private String mimeType = "application/pdf";

    @Column(name = "file_size")
    private Long fileSize;

    @Column(name = "checksum_sha256", length = 64)
    private String checksumSha256;

    @Column(name = "generated_at")
    private LocalDateTime generatedAt;

    @Column(name = "generated_by", length = 150)
    private String generatedBy;

    @Column(name = "template_version", length = 50)
    @Builder.Default
    private String templateVersion = "v1.4";

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "error_category", length = 100)
    private String errorCategory;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;
}
