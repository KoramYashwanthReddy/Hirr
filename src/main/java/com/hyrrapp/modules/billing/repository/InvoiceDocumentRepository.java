package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.InvoiceDocumentEntity;
import com.hyrrapp.modules.billing.entity.InvoiceDocumentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceDocumentRepository extends JpaRepository<InvoiceDocumentEntity, Long> {

    Optional<InvoiceDocumentEntity> findByInvoiceIdAndDocumentVersion(Long invoiceId, Integer documentVersion);

    Optional<InvoiceDocumentEntity> findTopByInvoiceIdOrderByDocumentVersionDesc(Long invoiceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM InvoiceDocumentEntity d WHERE d.invoiceId = :invoiceId ORDER BY d.documentVersion DESC")
    List<InvoiceDocumentEntity> findByInvoiceIdForUpdate(@Param("invoiceId") Long invoiceId);

    List<InvoiceDocumentEntity> findByInvoiceIdOrderByDocumentVersionDesc(Long invoiceId);

    List<InvoiceDocumentEntity> findByStatus(InvoiceDocumentStatus status);

    long countByStatus(InvoiceDocumentStatus status);

    List<InvoiceDocumentEntity> findByChecksumSha256(String checksumSha256);

    Page<InvoiceDocumentEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
