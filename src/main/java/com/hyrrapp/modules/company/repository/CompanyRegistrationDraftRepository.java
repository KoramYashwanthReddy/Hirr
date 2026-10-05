package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyRegistrationDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanyRegistrationDraftRepository extends JpaRepository<CompanyRegistrationDraft, Long> {

    Optional<CompanyRegistrationDraft> findByUserId(Long userId);

    void deleteByUserId(Long userId);
}
