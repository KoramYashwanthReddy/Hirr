package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentPostReviewEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IncidentPostReviewRepository extends JpaRepository<IncidentPostReviewEntity, Long> {

    Optional<IncidentPostReviewEntity> findByReviewId(String reviewId);

    Optional<IncidentPostReviewEntity> findByIncidentReference(String incidentReference);
}

