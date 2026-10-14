package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyDocumentRepository extends JpaRepository<CompanyDocument, Long> {
    List<CompanyDocument> findByCompanyIdOrderByUploadedAtDesc(Long companyId);

    Optional<CompanyDocument> findByIdAndCompany_Id(Long id, Long companyId);
}
