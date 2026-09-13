package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyChangeRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanyChangeRequestRepository extends JpaRepository<CompanyChangeRequest, Long> {
    List<CompanyChangeRequest> findByCompanyIdOrderBySubmittedAtDesc(Long companyId);
    List<CompanyChangeRequest> findByCompanyIdAndStatus(Long companyId, String status);
    long countByCompanyId(Long companyId);
}
