package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.ActivationStatus;
import com.hyrrapp.modules.company.entity.RoleActivationProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RoleActivationProfileRepository extends JpaRepository<RoleActivationProfile, Long> {

    Optional<RoleActivationProfile> findByInvitationId(Long invitationId);

    Optional<RoleActivationProfile> findByInvitationIdAndUserId(Long invitationId, Long userId);

    Optional<RoleActivationProfile> findByUserIdAndCompanyId(Long userId, Long companyId);

    Optional<RoleActivationProfile> findByUserIdAndCompanyIdAndStatus(Long userId, Long companyId, ActivationStatus status);

    List<RoleActivationProfile> findAllByUserId(Long userId);

    List<RoleActivationProfile> findAllByStatusAndUpdatedAtBeforeAndResumeEmailSentAtIsNull(ActivationStatus status, java.time.LocalDateTime dateTime);
}
