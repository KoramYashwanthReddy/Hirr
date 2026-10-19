package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyMedia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyMediaRepository extends JpaRepository<CompanyMedia, Long> {

    List<CompanyMedia> findByCompanyIdOrderByDisplayOrderAscCreatedAtAsc(Long companyId);

    List<CompanyMedia> findByCompanyIdAndIsPublishedTrueOrderByDisplayOrderAscCreatedAtAsc(Long companyId);

    Optional<CompanyMedia> findByIdAndCompanyId(Long id, Long companyId);

    void deleteByIdAndCompanyId(Long id, Long companyId);

    long countByCompanyId(Long companyId);
}
