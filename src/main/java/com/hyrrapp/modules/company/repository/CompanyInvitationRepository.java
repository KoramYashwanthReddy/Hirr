package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyInvitationRepository extends JpaRepository<CompanyInvitation, Long> {

    Optional<CompanyInvitation> findByToken(String token);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invitation from CompanyInvitation invitation where invitation.token = :token")
    Optional<CompanyInvitation> findByTokenForUpdate(@Param("token") String token);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invitation from CompanyInvitation invitation where invitation.id = :id")
    Optional<CompanyInvitation> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invitation from CompanyInvitation invitation where invitation.company.id = :companyId "
            + "and lower(invitation.email) = lower(:email) and invitation.status = :status order by invitation.id")
    List<CompanyInvitation> findByCompanyAndEmailAndStatusForUpdate(
            @Param("companyId") Long companyId, @Param("email") String email,
            @Param("status") InvitationStatus status);

    List<CompanyInvitation> findByCompanyId(Long companyId);

    List<CompanyInvitation> findByCompanyIdAndStatus(Long companyId, InvitationStatus status);

    List<CompanyInvitation> findAllByCompanyIdAndEmailAndStatus(Long companyId, String email, InvitationStatus status);

    Optional<CompanyInvitation> findByCompanyIdAndEmailAndStatus(Long companyId, String email, InvitationStatus status);

    boolean existsByCompanyIdAndEmailAndStatus(Long companyId, String email, InvitationStatus status);

    long countByCompanyIdAndStatus(Long companyId, InvitationStatus status);

    List<CompanyInvitation> findAllByStatusAndCreatedAtBeforeAndReminderSentAtIsNull(InvitationStatus status, java.time.LocalDateTime dateTime);

    List<CompanyInvitation> findAllByStatusAndExpiresAtBeforeAndExpiringSoonSentAtIsNull(InvitationStatus status, java.time.LocalDateTime dateTime);

    List<CompanyInvitation> findAllByStatusAndExpiresAtBefore(InvitationStatus status, java.time.LocalDateTime dateTime);
}
