package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyVerificationCaseRepository extends JpaRepository<CompanyVerificationCase, Long>, JpaSpecificationExecutor<CompanyVerificationCase> {

    Optional<CompanyVerificationCase> findByCaseNumber(String caseNumber);

    Optional<CompanyVerificationCase> findByCompanyId(Long companyId);

    Optional<CompanyVerificationCase> findByOwnerUserId(Long ownerUserId);

    boolean existsByCompanyId(Long companyId);

    @Query("""
        SELECT c FROM CompanyVerificationCase c
        JOIN c.company comp
        JOIN c.ownerUser owner
        WHERE (:status IS NULL OR c.status = :status)
        AND (:stage IS NULL OR c.currentStage = :stage)
        AND (:search IS NULL OR LOWER(c.caseNumber) LIKE LOWER(CONCAT('%', :search, '%'))
             OR LOWER(comp.name) LIKE LOWER(CONCAT('%', :search, '%'))
             OR LOWER(comp.domain) LIKE LOWER(CONCAT('%', :search, '%'))
             OR LOWER(owner.email) LIKE LOWER(CONCAT('%', :search, '%')))
    """)
    Page<CompanyVerificationCase> searchCases(
            @Param("status") VerificationCaseStatus status,
            @Param("stage") VerificationStageType stage,
            @Param("search") String search,
            Pageable pageable
    );
}
