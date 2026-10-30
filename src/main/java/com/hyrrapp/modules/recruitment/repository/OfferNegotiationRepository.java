package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.OfferNegotiation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OfferNegotiationRepository extends JpaRepository<OfferNegotiation, Long> {

    List<OfferNegotiation> findByOfferIdOrderByRoundNumberDesc(Long offerId);

    Page<OfferNegotiation> findByOfferId(Long offerId, Pageable pageable);

    Optional<OfferNegotiation> findFirstByOfferIdOrderByRoundNumberDesc(Long offerId);

    Optional<OfferNegotiation> findFirstByOfferIdAndStatus(Long offerId, String status);

    long countByOfferId(Long offerId);
}

