package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.Company;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;
import jakarta.persistence.LockModeType;

@Repository
public interface CompanyRepository extends JpaRepository<Company, Long> {

    Optional<Company> findFirstByOrderByIdAsc();

    @Query("SELECT c FROM Company c WHERE (:query = '' OR " +
            "LOWER(COALESCE(c.name, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(c.domain, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
            "LOWER(COALESCE(c.verification, '')) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY c.id ASC")
    List<Company> searchGlobal(@Param("query") String query, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Company c WHERE c.id = :id")
    Optional<Company> findByIdForUpdate(@Param("id") Long id);

    boolean existsByDomain(String domain);

    boolean existsByName(String name);

    List<Company> findAllByNameIgnoreCase(String name);

    Optional<Company> findByDomain(String domain);

    @Query("SELECT c FROM Company c WHERE " +
           "(:query IS NULL OR :query = '' OR " +
           " LOWER(COALESCE(c.name, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(c.domain, '')) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(COALESCE(c.email, '')) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "((:status = 'DELETED' AND (c.deleted = true OR c.status = 'DELETED')) OR " +
           " (:status IS NULL OR :status = '' OR :status = 'ALL' OR :status = 'ALL_WITH_DELETED') OR " +
           " (:status != 'DELETED' AND (c.deleted IS NULL OR c.deleted = false) AND (c.status = :status OR (c.verification = :status AND :status = 'VERIFIED')))) AND " +
           "(:verification IS NULL OR :verification = '' OR :verification = 'ALL' OR c.verification = :verification) AND " +
           "(:industry IS NULL OR :industry = '' OR :industry = 'ALL' OR LOWER(COALESCE(c.industry, '')) = LOWER(:industry)) AND " +
           "(:location IS NULL OR :location = '' OR :location = 'ALL' OR LOWER(COALESCE(c.city, '')) LIKE LOWER(CONCAT('%', :location, '%')) OR LOWER(COALESCE(c.country, '')) LIKE LOWER(CONCAT('%', :location, '%')))")
    Page<Company> searchCompanies(@Param("query") String query,
                                  @Param("status") String status,
                                  @Param("verification") String verification,
                                  @Param("industry") String industry,
                                  @Param("location") String location,
                                  Pageable pageable);

    long countByStatus(String status);

    long countByStatusAndDeletedFalse(String status);

    long countByVerification(String verification);

    long countByVerificationAndDeletedFalse(String verification);

    long countByDeletedTrue();

    long countByDeletedFalse();

    @Query("SELECT COUNT(c) FROM Company c WHERE (c.deleted IS NULL OR c.deleted = false) AND c.status != 'SUSPENDED' AND c.verification != 'VERIFIED'")
    long countPendingVerification();

    @Query("SELECT c FROM Company c WHERE c.id != :companyId AND (c.deleted IS NULL OR c.deleted = false) AND UPPER(TRIM(c.taxIdEin)) = UPPER(TRIM(:taxId))")
    List<Company> findConflictingTaxId(@Param("companyId") Long companyId, @Param("taxId") String taxId);

    @Query("SELECT c FROM Company c WHERE c.id != :companyId AND (c.deleted IS NULL OR c.deleted = false) AND UPPER(TRIM(c.businessRegistrationNo)) = UPPER(TRIM(:regNo))")
    List<Company> findConflictingRegistrationNo(@Param("companyId") Long companyId, @Param("regNo") String regNo);

    Optional<Company> findFirstByBusinessRegistrationNoIgnoreCaseAndDeletedFalse(String businessRegistrationNo);

    Optional<Company> findFirstByTaxIdEinIgnoreCaseAndDeletedFalse(String taxIdEin);

    Optional<Company> findFirstByDomainIgnoreCaseAndDeletedFalse(String domain);

    @Query("SELECT c FROM Company c WHERE (c.deleted IS NULL OR c.deleted = false) AND (c.status IS NULL OR c.status = 'ACTIVE') AND (c.verification IS NULL OR c.verification = 'VERIFIED')")
    List<Company> findEligibleRecommendationCompanies();
}
