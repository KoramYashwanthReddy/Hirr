package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralCampaignRepository extends JpaRepository<ReferralCampaignEntity, Long>, JpaSpecificationExecutor<ReferralCampaignEntity> {

    Optional<ReferralCampaignEntity> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByIdAndCompanyId(Long id, Long companyId);

    List<ReferralCampaignEntity> findByCompanyId(Long companyId);

    Page<ReferralCampaignEntity> findByCompanyId(Long companyId, Pageable pageable);

    List<ReferralCampaignEntity> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);

    Optional<ReferralCampaignEntity> findByCompanyIdAndCampaignCode(Long companyId, String campaignCode);

    boolean existsByCompanyIdAndCampaignCode(Long companyId, String campaignCode);

    List<ReferralCampaignEntity> findByCompanyIdAndStatus(Long companyId, ReferralCampaignStatus status);

    Page<ReferralCampaignEntity> findByCompanyIdAndStatus(Long companyId, ReferralCampaignStatus status, Pageable pageable);

    Page<ReferralCampaignEntity> findByCompanyIdAndNameContainingIgnoreCase(Long companyId, String name, Pageable pageable);

    Page<ReferralCampaignEntity> findByCompanyIdAndStatusAndNameContainingIgnoreCase(
            Long companyId, ReferralCampaignStatus status, String name, Pageable pageable);

    List<ReferralCampaignEntity> findByCompanyIdAndReferralType(Long companyId, ReferralType referralType);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, ReferralCampaignStatus status);

    // Lifecycle scheduling queries
    List<ReferralCampaignEntity> findByStatusAndStartDateLessThanEqual(ReferralCampaignStatus status, LocalDateTime dateTime);

    List<ReferralCampaignEntity> findByStatusAndEndDateLessThanEqual(ReferralCampaignStatus status, LocalDateTime dateTime);

    List<ReferralCampaignEntity> findByCompanyIdAndStatusAndStartDateLessThanEqual(
            Long companyId, ReferralCampaignStatus status, LocalDateTime dateTime);

    List<ReferralCampaignEntity> findByCompanyIdAndStatusAndEndDateLessThanEqual(
            Long companyId, ReferralCampaignStatus status, LocalDateTime dateTime);

    @Query("SELECT c FROM ReferralCampaignEntity c WHERE c.companyId = :companyId " +
           "AND (:status IS NULL OR c.status = :status) " +
           "AND (CAST(:query AS string) IS NULL OR LOWER(c.name) LIKE CAST(:query AS string) OR LOWER(c.campaignCode) LIKE CAST(:query AS string))")
    Page<ReferralCampaignEntity> searchCampaigns(
            @Param("companyId") Long companyId,
            @Param("status") ReferralCampaignStatus status,
            @Param("query") String query,
            Pageable pageable);

    @Query("SELECT c FROM ReferralCampaignEntity c WHERE c.companyId = :companyId " +
           "AND (:status IS NULL OR c.status = :status) " +
           "AND (CAST(:query AS string) IS NULL OR LOWER(c.name) LIKE CAST(:query AS string) OR LOWER(c.campaignCode) LIKE CAST(:query AS string)) " +
           "AND (:jobId IS NULL OR EXISTS (SELECT 1 FROM ReferralCampaignJobEntity cj WHERE cj.campaignId = c.id AND cj.companyId = :companyId AND cj.jobId = :jobId))")
    Page<ReferralCampaignEntity> searchCampaignsByJob(
            @Param("companyId") Long companyId,
            @Param("status") ReferralCampaignStatus status,
            @Param("query") String query,
            @Param("jobId") Long jobId,
            Pageable pageable);

    List<ReferralCampaignEntity> findByCompanyIdAndPolicyVersionId(Long companyId, Long policyVersionId);

    long deleteByIdAndCompanyId(Long id, Long companyId);

    long countByStatus(ReferralCampaignStatus status);

    @Query("SELECT c.status, COUNT(c) FROM ReferralCampaignEntity c GROUP BY c.status")
    List<Object[]> countGroupedByStatus();
}
