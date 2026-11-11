package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.JobOffer;
import com.hyrrapp.modules.recruitment.enums.OfferStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface JobOfferRepository extends JpaRepository<JobOffer, Long> {

    Optional<JobOffer> findByIdAndCompanyId(Long id, Long companyId);

    Optional<JobOffer> findByApplicationIdAndCompanyId(Long applicationId, Long companyId);

    Optional<JobOffer> findByApplicationId(Long applicationId);

    List<JobOffer> findByCompanyId(Long companyId);

    Page<JobOffer> findByCompanyId(Long companyId, Pageable pageable);

    Page<JobOffer> findByCompanyIdAndStatus(Long companyId, OfferStatus status, Pageable pageable);

    long countByCompanyIdAndStatus(Long companyId, OfferStatus status);

    long countByCompanyIdAndStatusAndCreatedAtBefore(Long companyId, OfferStatus status, java.time.LocalDateTime createdAt);

    long countByCompanyId(Long companyId);

    List<JobOffer> findByCandidateId(Long candidateId);

    Optional<JobOffer> findByIdAndCandidateId(Long id, Long candidateId);

    List<JobOffer> findByJobId(Long jobId);

    boolean existsByApplicationIdAndStatusNotIn(Long applicationId, Collection<OfferStatus> terminalStatuses);

    // ─── MODULE 25 WORKFLOW QUERIES ───

    Optional<JobOffer> findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(Long applicationId);

    Optional<JobOffer> findFirstByApplicationIdAndIsSupersededFalseOrderByIdDesc(Long applicationId);

    Page<JobOffer> findByCompanyIdAndIsSupersededFalse(Long companyId, Pageable pageable);

    Page<JobOffer> findByCompanyIdAndStatusAndIsSupersededFalse(Long companyId, OfferStatus status, Pageable pageable);

    // ─── MODULE 26 CANDIDATE & EXPIRATION QUERIES ───

    Page<JobOffer> findByCandidateIdAndIsSupersededFalse(Long candidateId, Pageable pageable);

    List<JobOffer> findByStatusAndExpirationDateBeforeAndIsSupersededFalse(OfferStatus status, java.time.LocalDateTime dateTime);
}
