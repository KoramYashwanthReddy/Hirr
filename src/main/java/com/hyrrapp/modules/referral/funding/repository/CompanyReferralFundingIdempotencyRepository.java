package com.hyrrapp.modules.referral.funding.repository;

import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingIdempotencyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyReferralFundingIdempotencyRepository extends JpaRepository<CompanyReferralFundingIdempotencyEntity, Long> {

    Optional<CompanyReferralFundingIdempotencyEntity> findByIdempotencyKey(String idempotencyKey);
}

