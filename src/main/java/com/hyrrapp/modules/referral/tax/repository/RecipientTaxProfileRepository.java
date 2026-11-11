package com.hyrrapp.modules.referral.tax.repository;

import com.hyrrapp.modules.referral.tax.entity.RecipientTaxProfileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecipientTaxProfileRepository extends JpaRepository<RecipientTaxProfileEntity, Long> {

    Optional<RecipientTaxProfileEntity> findByUserIdAndCompanyId(Long userId, Long companyId);

    Optional<RecipientTaxProfileEntity> findFirstByUserIdOrderByUpdatedAtDesc(Long userId);
}
