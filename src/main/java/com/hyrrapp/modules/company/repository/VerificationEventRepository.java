package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationEventRepository extends JpaRepository<VerificationEvent, Long> {
    List<VerificationEvent> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}
