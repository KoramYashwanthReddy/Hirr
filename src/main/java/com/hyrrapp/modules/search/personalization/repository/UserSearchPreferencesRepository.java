package com.hyrrapp.modules.search.personalization.repository;

import com.hyrrapp.modules.search.personalization.entity.UserSearchPreferences;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserSearchPreferencesRepository extends JpaRepository<UserSearchPreferences, Long> {
    Optional<UserSearchPreferences> findByUserId(Long userId);
    Optional<UserSearchPreferences> findByUserIdAndTenantId(Long userId, Long tenantId);
    void deleteByUserId(Long userId);
}

