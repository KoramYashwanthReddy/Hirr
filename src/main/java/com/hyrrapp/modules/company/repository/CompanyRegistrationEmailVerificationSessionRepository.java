package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyRegistrationEmailVerificationSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyRegistrationEmailVerificationSessionRepository extends JpaRepository<CompanyRegistrationEmailVerificationSession, Long> {

    Optional<CompanyRegistrationEmailVerificationSession> findTopByEmailHashAndStatusOrderByCreatedAtDesc(String emailHash, String status);

    Optional<CompanyRegistrationEmailVerificationSession> findByVerificationSessionToken(String verificationSessionToken);

    List<CompanyRegistrationEmailVerificationSession> findByEmailHashAndStatus(String emailHash, String status);
}
