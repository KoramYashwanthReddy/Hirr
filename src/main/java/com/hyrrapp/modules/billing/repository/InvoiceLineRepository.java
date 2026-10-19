package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.InvoiceLineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceLineRepository extends JpaRepository<InvoiceLineEntity, Long> {
    List<InvoiceLineEntity> findByInvoiceIdOrderByLineNumberAsc(Long invoiceId);
    void deleteByInvoiceId(Long invoiceId);
}
