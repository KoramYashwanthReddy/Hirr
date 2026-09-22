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
}
