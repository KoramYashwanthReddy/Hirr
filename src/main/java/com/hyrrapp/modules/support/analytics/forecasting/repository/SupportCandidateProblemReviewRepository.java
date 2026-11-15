package com.hyrrapp.modules.support.analytics.forecasting.repository;

import com.hyrrapp.modules.support.analytics.forecasting.entity.SupportCandidateProblemReviewEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportCandidateProblemReviewRepository extends JpaRepository<SupportCandidateProblemReviewEntity, Long> {

    Optional<SupportCandidateProblemReviewEntity> findByCandidateKeyAndCompanyId(String candidateKey, String companyId);

    List<SupportCandidateProblemReviewEntity> findByCompanyId(String companyId);
}

