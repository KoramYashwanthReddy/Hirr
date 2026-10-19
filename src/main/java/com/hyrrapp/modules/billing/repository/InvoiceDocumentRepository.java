package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.InvoiceDocumentEntity;
import com.hyrrapp.modules.billing.entity.InvoiceDocumentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceDocumentRepository extends JpaRepository<InvoiceDocumentEntity, Long> {

    Optional<InvoiceDocumentEntity> findByInvoiceIdAndDocumentVersion(Long invoiceId, Integer documentVersion);

    Optional<InvoiceDocumentEntity> findTopByInvoiceIdOrderByDocumentVersionDesc(Long invoiceId);

    List<InvoiceDocumentEntity> findByInvoiceIdOrderByDocumentVersionDesc(Long invoiceId);

    List<InvoiceDocumentEntity> findByStatus(InvoiceDocumentStatus status);

    long countByStatus(InvoiceDocumentStatus status);

    List<InvoiceDocumentEntity> findByChecksumSha256(String checksumSha256);

    Page<InvoiceDocumentEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
