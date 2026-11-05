package com.hyrrapp.search.personalization.repository;

import com.hyrrapp.search.personalization.model.UserSearchPreferences;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA Repository for authoritative UserSearchPreferences (Module 71).
 */
@Repository
public interface UserSearchPreferencesRepository extends JpaRepository<UserSearchPreferences, Long> {

    Optional<UserSearchPreferences> findByUserId(Long userId);

    Optional<UserSearchPreferences> findByUserIdAndTenantId(Long userId, Long tenantId);

    void deleteByUserId(Long userId);
}

