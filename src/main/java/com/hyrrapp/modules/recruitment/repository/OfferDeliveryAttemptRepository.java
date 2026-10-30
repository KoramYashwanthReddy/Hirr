package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.OfferDeliveryAttempt;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OfferDeliveryAttemptRepository extends JpaRepository<OfferDeliveryAttempt, Long> {

    Optional<OfferDeliveryAttempt> findByIdempotencyKey(String idempotencyKey);

    List<OfferDeliveryAttempt> findByOfferIdOrderByAttemptTimestampDesc(Long offerId);

    Page<OfferDeliveryAttempt> findByOfferId(Long offerId, Pageable pageable);

    Page<OfferDeliveryAttempt> findByCompanyId(Long companyId, Pageable pageable);
}

