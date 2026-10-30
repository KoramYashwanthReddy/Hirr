package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.JobOfferAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobOfferActionRepository extends JpaRepository<JobOfferAction, Long> {

    List<JobOfferAction> findByOfferIdOrderByCreatedAtAsc(Long offerId);

    List<JobOfferAction> findByOfferIdOrderByCreatedAtDesc(Long offerId);
}

