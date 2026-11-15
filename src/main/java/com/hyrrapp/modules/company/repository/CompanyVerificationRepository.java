package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyVerification;
import com.hyrrapp.modules.company.entity.RiskLevel;
import com.hyrrapp.modules.company.entity.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyVerificationRepository extends JpaRepository<CompanyVerification, Long> {

    Optional<CompanyVerification> findByCompanyId(Long companyId);

    List<CompanyVerification> findByCompanyIdIn(java.util.Collection<Long> companyIds);

    Optional<CompanyVerification> findByEmailVerificationToken(String token);

    @Query("SELECT v FROM CompanyVerification v JOIN v.company c WHERE " +
           "(:query IS NULL OR :query = '' OR LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.domain) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.email) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR v.status = :status) AND " +
           "(:riskLevel IS NULL OR v.riskLevel = :riskLevel)")
    Page<CompanyVerification> searchVerifications(@Param("query") String query,
                                                 @Param("status") VerificationStatus status,
                                                 @Param("riskLevel") RiskLevel riskLevel,
                                                 Pageable pageable);

    long countByStatus(VerificationStatus status);

    long countByRiskLevel(RiskLevel riskLevel);

    List<CompanyVerification> findByStatus(VerificationStatus status);
}
