package com.hyrrapp.billing.repository;

import com.hyrrapp.billing.entity.BillingInvoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillingInvoiceRepository extends JpaRepository<BillingInvoice, Long> {

    List<BillingInvoice> findByCompanyIdOrderByPaidAtDesc(Long companyId);

    Optional<BillingInvoice> findByInvoiceNumber(String invoiceNumber);

    Optional<BillingInvoice> findBySubscriptionId(Long subscriptionId);
}
