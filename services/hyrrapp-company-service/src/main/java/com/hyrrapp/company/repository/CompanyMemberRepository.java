package com.hyrrapp.company.repository;

import com.hyrrapp.company.entity.CompanyMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyMemberRepository extends JpaRepository<CompanyMember, Long> {
    Optional<CompanyMember> findByCompanyIdAndUserId(Long companyId, Long userId);
    List<CompanyMember> findAllByCompanyId(Long companyId);
    List<CompanyMember> findAllByUserId(Long userId);
    boolean existsByCompanyIdAndUserId(Long companyId, Long userId);
    long countByCompanyIdAndStatus(Long companyId, String status);
}
