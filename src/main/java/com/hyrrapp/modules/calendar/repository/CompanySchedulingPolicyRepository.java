package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.calendar.entity.CompanySchedulingPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanySchedulingPolicyRepository extends JpaRepository<CompanySchedulingPolicy, Long> {

    Optional<CompanySchedulingPolicy> findByCompanyId(Long companyId);
}
