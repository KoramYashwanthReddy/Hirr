package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.FinalHiringConfirmation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface FinalHiringConfirmationRepository extends JpaRepository<FinalHiringConfirmation, Long> {

    Optional<FinalHiringConfirmation> findByWorkflowId(Long workflowId);

    Optional<FinalHiringConfirmation> findByApplicationId(Long applicationId);

    Optional<FinalHiringConfirmation> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    boolean existsByApplicationId(Long applicationId);
}

