package com.hyrrapp.modules.referral.credits.repository;

import com.hyrrapp.modules.referral.credits.entity.HirrCreditValuationPolicyEntity;
import com.hyrrapp.modules.referral.credits.enums.CreditPolicyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HirrCreditValuationPolicyRepository extends JpaRepository<HirrCreditValuationPolicyEntity, Long> {

    Optional<HirrCreditValuationPolicyEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<HirrCreditValuationPolicyEntity> findByValuationReference(String valuationReference);

    Optional<HirrCreditValuationPolicyEntity> findByValuationCodeAndValuationVersion(
            String valuationCode,
            Integer valuationVersion
    );

    Optional<HirrCreditValuationPolicyEntity> findFirstByValuationCodeOrderByValuationVersionDesc(String valuationCode);

    Optional<HirrCreditValuationPolicyEntity> findFirstByValuationCodeAndStatusOrderByValuationVersionDesc(
            String valuationCode,
            CreditPolicyStatus status
    );

    List<HirrCreditValuationPolicyEntity> findByValuationCodeOrderByValuationVersionDesc(String valuationCode);

    List<HirrCreditValuationPolicyEntity> findByStatusOrderByValuationCodeAscValuationVersionDesc(CreditPolicyStatus status);
}

