package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.ConsentStatus;
import com.hyrrapp.modules.user.entity.ConsentType;
import com.hyrrapp.modules.user.entity.UserConsent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserConsentRepository extends JpaRepository<UserConsent, Long> {
    List<UserConsent> findByUserId(Long userId);
    Optional<UserConsent> findByUserIdAndConsentType(Long userId, ConsentType consentType);
    boolean existsByUserIdAndConsentTypeAndStatus(Long userId, ConsentType consentType, ConsentStatus status);
    void deleteByUserId(Long userId);
}
