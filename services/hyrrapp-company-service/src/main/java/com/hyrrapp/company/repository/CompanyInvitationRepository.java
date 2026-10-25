package com.hyrrapp.company.repository;

import com.hyrrapp.company.entity.CompanyInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyInvitationRepository extends JpaRepository<CompanyInvitation, Long> {
    Optional<CompanyInvitation> findByTokenHash(String tokenHash);
    List<CompanyInvitation> findAllByCompanyId(Long companyId);
    Optional<CompanyInvitation> findByCompanyIdAndEmailAndStatus(Long companyId, String email, String status);
}
