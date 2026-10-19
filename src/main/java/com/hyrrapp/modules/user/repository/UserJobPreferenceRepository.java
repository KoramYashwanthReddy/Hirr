package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserJobPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserJobPreferenceRepository extends JpaRepository<UserJobPreference, Long> {
    Optional<UserJobPreference> findByUserId(Long userId);
    boolean existsByUserId(Long userId);
    void deleteByUserId(Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT p FROM UserJobPreference p WHERE p.user.id IN :userIds")
    java.util.List<UserJobPreference> findByUserIdIn(@org.springframework.data.repository.query.Param("userIds") java.util.Collection<Long> userIds);
}
