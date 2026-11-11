package com.hyrrapp.modules.referral.ledger.repository;

import com.hyrrapp.modules.referral.ledger.entity.ReferralFinancialTransactionClassificationEntity;
import com.hyrrapp.modules.referral.ledger.enums.TransactionClassificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralFinancialTransactionClassificationRepository extends JpaRepository<ReferralFinancialTransactionClassificationEntity, Long> {

    Optional<ReferralFinancialTransactionClassificationEntity> findByClassificationCode(String classificationCode);

    boolean existsByClassificationCode(String classificationCode);

    List<ReferralFinancialTransactionClassificationEntity> findByStatusOrderByClassificationCodeAsc(TransactionClassificationStatus status);

    List<ReferralFinancialTransactionClassificationEntity> findAllByOrderByClassificationCodeAsc();
}

