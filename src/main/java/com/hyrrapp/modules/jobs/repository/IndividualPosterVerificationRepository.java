package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.IndividualPosterVerification;
import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface IndividualPosterVerificationRepository extends JpaRepository<IndividualPosterVerification, Long> {
    Optional<IndividualPosterVerification> findByUserId(Long userId);
    Page<IndividualPosterVerification> findByStatus(PosterVerificationStatus status, Pageable pageable);
}
