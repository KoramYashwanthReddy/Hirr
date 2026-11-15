package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingRefundInquiryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBillingRefundInquiryRepository extends JpaRepository<SupportBillingRefundInquiryEntity, Long> {

    Optional<SupportBillingRefundInquiryEntity> findByInquiryReference(String inquiryReference);

    List<SupportBillingRefundInquiryEntity> findByCaseIdOrderByCreatedAtDesc(Long caseId);

    List<SupportBillingRefundInquiryEntity> findByTransactionId(Long transactionId);

    List<SupportBillingRefundInquiryEntity> findByInquiryStatus(String inquiryStatus);

    long countByInquiryStatus(String inquiryStatus);
}

