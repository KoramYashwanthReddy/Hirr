package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyMemberRepository extends JpaRepository<CompanyMember, Long> {

    @org.springframework.data.jpa.repository.Query(value = "SELECT * FROM company_members WHERE activation_data->>'id' = CAST(:activationId AS text)", nativeQuery = true)
    Optional<CompanyMember> findByActivationId(@org.springframework.data.repository.query.Param("activationId") Long activationId);

    @org.springframework.data.jpa.repository.Query(value = "SELECT * FROM company_members WHERE activation_data->>'invitationId' = CAST(:invitationId AS text)", nativeQuery = true)
    Optional<CompanyMember> findByActivationInvitationId(@org.springframework.data.repository.query.Param("invitationId") Long invitationId);

    @org.springframework.data.jpa.repository.Query(value = "SELECT * FROM company_members WHERE activation_data->>'status' = :status AND CAST(activation_data->>'updated_at' AS timestamp) < :cutoff AND activation_data->>'resume_email_sent_at' IS NULL", nativeQuery = true)
    List<CompanyMember> findIdleActivations(@org.springframework.data.repository.query.Param("status") String status,
                                            @org.springframework.data.repository.query.Param("cutoff") java.time.LocalDateTime cutoff);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT m FROM CompanyMember m WHERE m.id = :id")
    Optional<CompanyMember> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);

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
