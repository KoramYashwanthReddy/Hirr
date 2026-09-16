package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanyActivityLogRepository extends JpaRepository<CompanyActivityLog, Long> {

    List<CompanyActivityLog> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Page<CompanyActivityLog> findByCompanyIdOrderByCreatedAtDesc(Long companyId, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndCategoryIgnoreCase(Long companyId, String category);
}
