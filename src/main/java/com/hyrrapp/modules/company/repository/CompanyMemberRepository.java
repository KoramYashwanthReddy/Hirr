package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyMemberRepository extends JpaRepository<CompanyMember, Long> {

    @org.springframework.data.jpa.repository.Query("SELECT cm FROM CompanyMember cm JOIN FETCH cm.user JOIN FETCH cm.company WHERE cm.company.id = :companyId")
    List<CompanyMember> findByCompanyId(@org.springframework.data.repository.query.Param("companyId") Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT cm FROM CompanyMember cm JOIN FETCH cm.user JOIN FETCH cm.company WHERE cm.user.id = :userId")
    List<CompanyMember> findByUserId(@org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT cm FROM CompanyMember cm JOIN FETCH cm.user JOIN FETCH cm.company WHERE cm.user.id = :userId AND cm.company.id = :companyId")
    Optional<CompanyMember> findByUserIdAndCompanyId(@org.springframework.data.repository.query.Param("userId") Long userId, @org.springframework.data.repository.query.Param("companyId") Long companyId);

    @org.springframework.data.jpa.repository.Query("SELECT cm FROM CompanyMember cm JOIN FETCH cm.user JOIN FETCH cm.company WHERE cm.company.id = :companyId AND cm.user.id = :userId")
    Optional<CompanyMember> findByCompanyIdAndUserId(@org.springframework.data.repository.query.Param("companyId") Long companyId, @org.springframework.data.repository.query.Param("userId") Long userId);

    boolean existsByUserIdAndCompanyId(Long userId, Long companyId);

    boolean existsByCompanyIdAndUserId(Long companyId, Long userId);

    List<CompanyMember> findByCompanyIdAndRole(Long companyId, CompanyRole role);

    boolean existsByCompanyIdAndRole(Long companyId, CompanyRole role);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndRoleAndStatus(Long companyId, CompanyRole role, com.hyrrapp.modules.company.entity.CompanyMemberStatus status);

    List<CompanyMember> findByCompanyIdAndRoleAndStatus(Long companyId, CompanyRole role, com.hyrrapp.modules.company.entity.CompanyMemberStatus status);

    List<CompanyMember> findByCompanyIdAndStatus(Long companyId, com.hyrrapp.modules.company.entity.CompanyMemberStatus status);

    long countByCompanyIdAndStatus(Long companyId, com.hyrrapp.modules.company.entity.CompanyMemberStatus status);
}
