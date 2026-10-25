package com.hyrrapp.company.repository;

import com.hyrrapp.company.entity.CompanyAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanyAuditEventRepository extends JpaRepository<CompanyAuditEvent, Long> {
    List<CompanyAuditEvent> findAllByCompanyIdOrderByCreatedAtDesc(Long companyId);
}
