package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.PreHireWorkflow;
import com.hyrrapp.modules.recruitment.enums.PreHireWorkflowStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PreHireWorkflowRepository extends JpaRepository<PreHireWorkflow, Long> {

    Optional<PreHireWorkflow> findByApplicationId(Long applicationId);

    Optional<PreHireWorkflow> findByIdAndCompanyId(Long id, Long companyId);

    List<PreHireWorkflow> findByCandidateId(Long candidateId);

    List<PreHireWorkflow> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<PreHireWorkflow> findByCompanyIdAndStatus(Long companyId, PreHireWorkflowStatus status);

    boolean existsByApplicationId(Long applicationId);

    boolean existsByOfferIdAndOfferVersion(Long offerId, Integer offerVersion);
}

