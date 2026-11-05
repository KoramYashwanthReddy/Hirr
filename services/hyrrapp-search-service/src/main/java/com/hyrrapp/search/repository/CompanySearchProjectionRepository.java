package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.CompanySearchProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanySearchProjectionRepository extends JpaRepository<CompanySearchProjection, Long>, JpaSpecificationExecutor<CompanySearchProjection> {

    List<CompanySearchProjection> findByStatus(String status);

    List<CompanySearchProjection> findByIdGreaterThanOrderByIdAsc(Long id, Pageable pageable);

    @Query("SELECT DISTINCT c.industry FROM CompanySearchProjection c WHERE c.status = 'ACTIVE' AND c.industry IS NOT NULL")
    List<String> findDistinctIndustries();

    @Query("SELECT DISTINCT c.location FROM CompanySearchProjection c WHERE c.status = 'ACTIVE' AND c.location IS NOT NULL")
    List<String> findDistinctLocations();
}
